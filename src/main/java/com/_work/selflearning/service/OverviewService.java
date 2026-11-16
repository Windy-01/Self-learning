package com._work.selflearning.service;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;

import org.springframework.stereotype.Service;

import com._work.selflearning.dto.ReviewSheetDetail;
import com._work.selflearning.dto.SubmitRequest;
import com._work.selflearning.entity.AnswerRecordEntity;
import com._work.selflearning.entity.QuestionContent;
import com._work.selflearning.entity.QuestionEntity;
import com._work.selflearning.entity.ReviewSheetEntity;
import com._work.selflearning.entity.ReviewSheetQuestionEntity;
import com._work.selflearning.repositoty.QuestionRespository;
import com._work.selflearning.repositoty.ReviewSheetRepository;

/**
 * 复习卷业务：生成、详情、提交、历史、作废、删除。
 *
 * 抽题规则放在这里（属于业务策略）：先按标签/知识点缩小范围，
 * 再由 QuestionRespository 按得分率升序取题，薄弱题优先。
 */
@Service
public class OverviewService {
    private static final int DEFAULT_NUMBER = 10;

    private final ReviewSheetRepository reviewSheetRepo;
    private final QuestionRespository questionRepo;

    public OverviewService(ReviewSheetRepository reviewSheetRepo, QuestionRespository questionRepo) {
        this.reviewSheetRepo = reviewSheetRepo;
        this.questionRepo = questionRepo;
    }

    /**
     * 生成复习卷。
     *
     * @param number           抽题数量，null 或 <=0 取 10
     * @param tagId            按标签筛选，null 表示不限
     * @param knowledgePointId 按知识点筛选，null 表示不限
     */
    public ReviewSheetDetail generate(Long userid, Integer number, Long tagId,
                                      Long knowledgePointId, String title) throws Exception {
        int limit = number == null || number <= 0 ? DEFAULT_NUMBER : number;
        List<QuestionEntity> picked = questionRepo.pickQuestions(userid, tagId, knowledgePointId, limit);
        if (picked.isEmpty()) {
            throw new IllegalArgumentException("没有符合条件的题目，无法生成复习卷");
        }
        List<Long> questionIds = picked.stream().map(question -> question.question_id).toList();
        ReviewSheetEntity sheet = reviewSheetRepo.create(userid, title, questionIds);
        return detail(userid, sheet.review_sheet_id);
    }

    /** 复习卷详情：卷内题目按 seq_no，不含答案快照。 */
    public ReviewSheetDetail detail(Long userid, Long reviewSheetId) throws Exception {
        ReviewSheetEntity sheet = reviewSheetRepo.get(userid, reviewSheetId);
        if (sheet == null) {
            throw new NoSuchElementException("复习卷不存在或不属于当前学生：" + reviewSheetId);
        }
        List<ReviewSheetDetail.Item> items = new ArrayList<>();
        for (ReviewSheetQuestionEntity item : reviewSheetRepo.questions(reviewSheetId)) {
            items.add(new ReviewSheetDetail.Item(
                    item.review_sheet_question_id,
                    item.seq_no,
                    item.question_id,
                    new QuestionContent(item.content_snapshot),
                    reviewSheetRepo.imageUrls(item)));
        }
        return new ReviewSheetDetail(sheet, items);
    }

    /** status 传 null 表示不按状态过滤。 */
    public List<ReviewSheetEntity> history(Long userid, Integer status) {
        return reviewSheetRepo.list(userid, status);
    }

    /**
     * 提交复习卷：写作答记录、累加统计、回填总分并置为已提交。
     * 得分由请求带入，服务端只校验范围。
     */
    public ReviewSheetEntity submit(Long userid, Long reviewSheetId, SubmitRequest request) {
        List<AnswerRecordEntity> records = new ArrayList<>();
        if (request.getAnswers() != null) {
            for (SubmitRequest.Answer answer : request.getAnswers()) {
                AnswerRecordEntity record = new AnswerRecordEntity();
                record.review_sheet_question_id = answer.getReviewSheetQuestionId();
                record.question_id = answer.getQuestionId();
                record.user_answer = answer.getUserAnswer();
                record.score = answer.getScore();
                record.max_score = answer.getMaxScore();
                records.add(record);
            }
        }
        return reviewSheetRepo.submit(userid, reviewSheetId, records);
    }

    /** 作废复习卷（状态置 3）。 */
    public boolean cancel(Long userid, Long reviewSheetId) {
        return reviewSheetRepo.updateStatus(userid, reviewSheetId, ReviewSheetRepository.STATUS_CANCELLED);
    }

    public boolean delete(Long userid, Long reviewSheetId) {
        return reviewSheetRepo.delete(userid, reviewSheetId);
    }
}
