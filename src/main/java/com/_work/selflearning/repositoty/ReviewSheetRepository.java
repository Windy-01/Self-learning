package com._work.selflearning.repositoty;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com._work.selflearning.entity.AnswerRecordEntity;
import com._work.selflearning.entity.QuestionAnswerEntity;
import com._work.selflearning.entity.QuestionEntity;
import com._work.selflearning.entity.ReviewSheetEntity;
import com._work.selflearning.entity.ReviewSheetQuestionEntity;
import com._work.selflearning.mapper.AnswerRecordMapper;
import com._work.selflearning.mapper.QuestionMapper;
import com._work.selflearning.mapper.QuestionStatMapper;
import com._work.selflearning.mapper.ReviewSheetMapper;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.extern.slf4j.Slf4j;

/**
 * 复习卷域数据访问：reviewsheet + reviewsheetquestion，并负责提交时的作答落库与统计累加。
 *
 * 三个事务边界（对应 doc/数据库设计.md 第 7 节）：
 * 1. 生成：写卷头 + 按 seq_no 写题干/图片/答案快照，question_count 取实际写入数；
 * 2. 提交：写作答记录 + 累加 questionstat + 回填卷总分并置为已提交；
 * 3. 删除：删卷头与卷内题目实例，作答记录保留（属于学情历史）。
 */
@Slf4j
@Repository
public class ReviewSheetRepository {
    /** 0=已生成待作答 1=作答中 2=已提交 3=已作废 */
    public static final int STATUS_DRAFT = 0;
    public static final int STATUS_ANSWERING = 1;
    public static final int STATUS_SUBMITTED = 2;
    public static final int STATUS_CANCELLED = 3;

    private final ReviewSheetMapper reviewSheetMapper;
    private final QuestionMapper questionMapper;
    private final AnswerRecordMapper answerRecordMapper;
    private final QuestionStatMapper questionStatMapper;
    private final MinioRepo minioRepo;
    private final ObjectMapper objectMapper;

    public ReviewSheetRepository(ReviewSheetMapper reviewSheetMapper,
                                 QuestionMapper questionMapper,
                                 AnswerRecordMapper answerRecordMapper,
                                 QuestionStatMapper questionStatMapper,
                                 MinioRepo minioRepo,
                                 ObjectMapper objectMapper) {
        this.reviewSheetMapper = reviewSheetMapper;
        this.questionMapper = questionMapper;
        this.answerRecordMapper = answerRecordMapper;
        this.questionStatMapper = questionStatMapper;
        this.minioRepo = minioRepo;
        this.objectMapper = objectMapper;
    }

    // ---------------- 生成 ----------------

    /**
     * 生成复习卷：按传入顺序写入题目快照，答案一并快照，之后题目被改/删也不影响这张卷的判分。
     * 不存在的题目会被跳过；一道都不剩时抛异常，避免生成空卷。
     */
    @Transactional
    public ReviewSheetEntity create(Long userid, String title, List<Long> questionIds) {
        if (questionIds == null || questionIds.isEmpty()) {
            throw new IllegalArgumentException("复习卷至少要有一道题");
        }
        List<QuestionEntity> questions = new ArrayList<>();
        for (Long questionId : new LinkedHashSet<>(questionIds)) {
            QuestionEntity question = questionMapper.getQuestion(userid, questionId);
            if (question != null) {
                questions.add(question);
            }
        }
        if (questions.isEmpty()) {
            throw new IllegalArgumentException("没有可用的题目，无法生成复习卷");
        }
        Map<Long, String> answers = answers(questions);

        ReviewSheetEntity sheet = new ReviewSheetEntity();
        sheet.userid = userid;
        sheet.title = title;
        sheet.status = STATUS_DRAFT;
        sheet.question_count = questions.size();
        reviewSheetMapper.newReviewSheet(sheet);

        int seqNo = 1;
        for (QuestionEntity question : questions) {
            ReviewSheetQuestionEntity item = new ReviewSheetQuestionEntity();
            item.review_sheet_id = sheet.review_sheet_id;
            item.question_id = question.question_id;
            item.seq_no = seqNo++;
            item.content_snapshot = question.content;
            item.image_keys_snapshot = question.image_keys;
            item.answer_snapshot = answers.get(question.question_id);
            reviewSheetMapper.newReviewSheetQuestion(item);
        }
        return reviewSheetMapper.getReviewSheet(userid, sheet.review_sheet_id);
    }

    // ---------------- 读取 ----------------

    public ReviewSheetEntity get(Long userid, Long reviewSheetId) {
        return reviewSheetMapper.getReviewSheet(userid, reviewSheetId);
    }

    /** status 传 null 表示不按状态过滤。 */
    public List<ReviewSheetEntity> list(Long userid, Integer status) {
        return reviewSheetMapper.listReviewSheets(userid, status);
    }

    /** 卷内题目（按 seq_no），不含答案快照，可直接给作答端。 */
    public List<ReviewSheetQuestionEntity> questions(Long reviewSheetId) {
        return reviewSheetMapper.listReviewSheetQuestions(reviewSheetId);
    }

    /** 判分专用：某道卷内题的答案快照。 */
    public String answerSnapshot(Long reviewSheetQuestionId) {
        return reviewSheetMapper.getAnswerSnapshot(reviewSheetQuestionId);
    }

    /** 把快照里的 image_keys 转成预签名 URL，前端拿到的仍是抽题当时的图片。 */
    public List<String> imageUrls(ReviewSheetQuestionEntity item) throws Exception {
        return minioRepo.getPresignedUrls(imageKeys(item.image_keys_snapshot));
    }

    // ---------------- 提交 ----------------

    /**
     * 提交复习卷。
     *
     * @param answers 服务端判分后的作答，userid / source_type 由本方法覆盖；
     *                score 与 max_score 同时为 null 表示该题未评分，不计入总分与统计
     */
    @Transactional
    public ReviewSheetEntity submit(Long userid, Long reviewSheetId, List<AnswerRecordEntity> answers) {
        ReviewSheetEntity sheet = reviewSheetMapper.getReviewSheet(userid, reviewSheetId);
        if (sheet == null) {
            throw new IllegalArgumentException("复习卷不存在或不属于当前学生");
        }
        if (sheet.status != null && sheet.status == STATUS_SUBMITTED) {
            throw new IllegalStateException("复习卷已提交，不能重复提交");
        }
        if (sheet.status != null && sheet.status == STATUS_CANCELLED) {
            throw new IllegalStateException("复习卷已作废，不能提交");
        }

        Set<Long> sheetQuestionIds = new HashSet<>();
        for (ReviewSheetQuestionEntity item : questions(reviewSheetId)) {
            sheetQuestionIds.add(item.review_sheet_question_id);
        }

        BigDecimal totalScore = BigDecimal.ZERO;
        BigDecimal totalMaxScore = BigDecimal.ZERO;

        if (answers != null) {
            for (AnswerRecordEntity answer : answers) {
                validateAnswer(answer);
                if (!sheetQuestionIds.contains(answer.review_sheet_question_id)) {
                    throw new IllegalArgumentException(
                            "作答记录不属于该复习卷: " + answer.review_sheet_question_id);
                }
                answer.userid = userid;
                answer.source_type = "review_sheet";
                answerRecordMapper.newAnswerRecord(answer);

                if (answer.score != null) {
                    questionStatMapper.upsertQuestionStat(userid, answer.question_id,
                            answer.score, answer.max_score);
                    totalScore = totalScore.add(answer.score);
                    totalMaxScore = totalMaxScore.add(answer.max_score);
                }
            }
        }
        reviewSheetMapper.submitReviewSheet(userid, reviewSheetId, totalScore, totalMaxScore);
        return reviewSheetMapper.getReviewSheet(userid, reviewSheetId);
    }

    // ---------------- 状态与删除 ----------------

    /**
     * 只改「作答中 / 已作废」这类状态。
     * 置为已提交必须走 submit，否则会出现 status=2 但 submitted_at 与总分都是空的行。
     */
    @Transactional
    public boolean updateStatus(Long userid, Long reviewSheetId, Integer status) {
        if (status == null || status == STATUS_SUBMITTED) {
            throw new IllegalArgumentException("提交请使用 submit，这里只接受作答中或已作废");
        }
        return reviewSheetMapper.updateReviewSheetStatus(userid, reviewSheetId, status) > 0;
    }

    /**
     * 删除复习卷：删卷头与卷内题目实例。
     * 作答记录保留（属于学情历史，仍可按 question_id 查），review_sheet_question_id 会成为悬空值。
     */
    @Transactional
    public boolean delete(Long userid, Long reviewSheetId) {
        if (reviewSheetMapper.getReviewSheet(userid, reviewSheetId) == null) {
            return false;
        }
        reviewSheetMapper.deleteReviewSheetQuestions(reviewSheetId);
        return reviewSheetMapper.deleteReviewSheet(userid, reviewSheetId) > 0;
    }

    // ---------------- 内部 ----------------

    private void validateAnswer(AnswerRecordEntity answer) {
        if (answer.review_sheet_question_id == null) {
            throw new IllegalArgumentException("复习卷作答必须带 review_sheet_question_id");
        }
        if (answer.question_id == null) {
            throw new IllegalArgumentException("作答记录必须带 question_id");
        }
        boolean scored = answer.score != null;
        if (scored != (answer.max_score != null)) {
            throw new IllegalArgumentException("得分与满分必须同时为空或同时有值");
        }
        if (scored) {
            if (answer.max_score.signum() <= 0) {
                throw new IllegalArgumentException("满分必须大于 0");
            }
            if (answer.score.signum() < 0 || answer.score.compareTo(answer.max_score) > 0) {
                throw new IllegalArgumentException("得分必须在 0 到满分之间");
            }
        }
    }

    /** 批量取答案内容，作为答案快照；没有答案的题目快照为 null。 */
    private Map<Long, String> answers(List<QuestionEntity> questions) {
        List<Long> questionIds = new ArrayList<>(questions.size());
        for (QuestionEntity question : questions) {
            questionIds.add(question.question_id);
        }
        Map<Long, String> answers = new LinkedHashMap<>();
        for (QuestionAnswerEntity answer : questionMapper.listQuestionAnswers(questionIds)) {
            if (answer.content != null) {
                answers.put(answer.question_id, answer.content);
            }
        }
        return answers;
    }

    private List<String> imageKeys(String imageKeysJson) {
        if (imageKeysJson == null || imageKeysJson.isBlank()) {
            return List.of();
        }
        try {
            List<String> keys = objectMapper.readValue(imageKeysJson, new TypeReference<List<String>>() {
            });
            return keys == null ? List.of() : keys;
        } catch (Exception e) {
            log.warn("image_keys_snapshot 解析失败，按无图片处理：{}", imageKeysJson);
            return List.of();
        }
    }
}
