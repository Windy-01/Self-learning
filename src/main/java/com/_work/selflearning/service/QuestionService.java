package com._work.selflearning.service;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com._work.selflearning.dto.AnswerRecordView;
import com._work.selflearning.dto.QuestionDetail;
import com._work.selflearning.dto.QuestionRequest;
import com._work.selflearning.dto.QuestionSummary;
import com._work.selflearning.dto.SearchResponse;
import com._work.selflearning.dto.UploadedImage;
import com._work.selflearning.entity.AnswerRecordEntity;
import com._work.selflearning.entity.KnowledgePointEntity;
import com._work.selflearning.entity.QuestionAnswerEntity;
import com._work.selflearning.entity.QuestionBatchEntity;
import com._work.selflearning.entity.QuestionContent;
import com._work.selflearning.entity.QuestionEntity;
import com._work.selflearning.entity.TagEntity;
import com._work.selflearning.repositoty.ESRepo;
import com._work.selflearning.repositoty.QuestionRespository;

import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * 题目业务：图片上传、题目增删改查、标签/知识点挂载、作答历史。
 *
 * 学生身份由 controller 从安全上下文取，这里统一以 userid 入参，
 * 所有读写都带 userid，避免跨学生串数据。
 */
@Service
public class QuestionService {
    private final QuestionRespository questionRepo;
    /** Spring Boot 4 只把 Jackson 3 注册成 bean，这里处理的是库里的 JSON 字符串，沿用 Jackson 2。 */
    private static final ObjectMapper JSON = new ObjectMapper();

    public QuestionService(QuestionRespository questionRepo) {
        this.questionRepo = questionRepo;
    }

    // ---------------- 图片 ----------------

    /** 单独上传一张图片（前端裁切后逐张传），返回 key 与可预览的 URL。 */
    public UploadedImage uploadImage(MultipartFile file) throws Exception {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("上传文件为空");
        }
        String key = questionRepo.saveImage(file.getInputStream(), file.getSize(),
                file.getContentType(), file.getOriginalFilename());
        return new UploadedImage(key, questionRepo.imageUrl(key));
    }

    // ---------------- 题目 ----------------

    /**
     * 上传整张试卷并创建一道题：图片入 MinIO，同时建一个上传批次。
     * content 必须是合法的题干 JSON，原样落库。
     */
    public Long upload(Long userid, MultipartFile file, String content) throws Exception {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("上传文件为空");
        }
        parseContent(content);

        String key = questionRepo.saveImage(file.getInputStream(), file.getSize(),
                file.getContentType(), file.getOriginalFilename());

        QuestionBatchEntity batch = new QuestionBatchEntity();
        batch.userid = userid;
        batch.source_type = "photo";
        batch.original_image_keys = json(List.of(key));
        Long batchId = questionRepo.createBatch(batch);

        QuestionEntity question = new QuestionEntity();
        question.userid = userid;
        question.source_batch_id = batchId;
        question.content = content;
        question.image_keys = json(List.of(key));
        question.status = "unresolved";
        return questionRepo.create(question, null);
    }

    /** 按解决状态列题；status 传 null 表示全部。 */
    public List<QuestionSummary> list(Long userid, String status) throws Exception {
        List<QuestionSummary> summaries = new ArrayList<>();
        for (QuestionEntity question : questionRepo.list(userid, status)) {
            QuestionContent content = parseQuietly(question.content);
            summaries.add(new QuestionSummary(
                    question.question_id,
                    content == null ? null : content.getType(),
                    content == null ? null : content.getChoice_mode(),
                    content == null ? null : content.getStem_markup(),
                    question.status,
                    question.source,
                    questionRepo.imageUrls(question.image_keys),
                    question.created_at));
        }
        return summaries;
    }

    public QuestionDetail detail(Long userid, Long questionId) throws Exception {
        QuestionEntity question = require(userid, questionId);
        QuestionAnswerEntity answer = questionRepo.getAnswer(questionId);
        return new QuestionDetail(
                question.question_id,
                new QuestionContent(question.content),
                questionRepo.imageUrls(question.image_keys),
                answer == null ? null : answer.content,
                answer == null ? List.of() : questionRepo.imageUrls(answer.image_keys),
                question.status,
                question.source,
                question.created_at,
                questionRepo.listTags(userid, questionId),
                questionRepo.listKnowledgePoints(userid, questionId),
                questionRepo.getStat(userid, questionId));
    }

    /**
     * 更新题目：只覆盖请求里非 null 的字段，避免把没传的字段清空。
     * answer 非 null 时同时更新答案（没有就新建）。
     */
    public QuestionDetail update(Long userid, Long questionId, QuestionRequest request) throws Exception {
        QuestionEntity question = require(userid, questionId);
        if (request.getContent() != null) {
            parseContent(request.getContent());
            question.content = request.getContent();
        }
        if (request.getSource() != null) {
            question.source = request.getSource();
        }
        if (request.getStatus() != null) {
            question.status = request.getStatus();
        }
        if (request.getImageKeys() != null) {
            question.image_keys = json(request.getImageKeys());
        }
        questionRepo.update(question);

        if (request.getAnswer() != null) {
            questionRepo.saveAnswer(questionId, request.getAnswer(),
                    request.getAnswerImageKeys() == null ? null : json(request.getAnswerImageKeys()));
        }
        return detail(userid, questionId);
    }

    public boolean delete(Long userid, Long questionId) {
        return questionRepo.delete(userid, questionId);
    }

    // ---------------- 搜索 ----------------

    /** 走 ES 搜索，只能搜到自己的题目。 */
    public SearchResponse search(Long userid, String keyword, int page, int size) throws Exception {
        ESRepo.SearchResult result = questionRepo.search(userid, keyword, page, size);
        List<SearchResponse.Hit> hits = result.items().stream()
                .map(content -> new SearchResponse.Hit(
                        content.getQuestion_id(), content.getType(),
                        content.getChoice_mode(), content.getStem_markup()))
                .toList();
        return new SearchResponse(result.total(), page, size, hits);
    }

    // ---------------- 标签 / 知识点 ----------------

    public List<TagEntity> listTags(Long userid, Long questionId) {
        require(userid, questionId);
        return questionRepo.listTags(userid, questionId);
    }

    public boolean addTag(Long userid, Long questionId, Long tagId) {
        require(userid, questionId);
        return questionRepo.addTag(questionId, tagId);
    }

    public boolean removeTag(Long userid, Long questionId, Long tagId) {
        require(userid, questionId);
        return questionRepo.removeTag(questionId, tagId);
    }

    public List<KnowledgePointEntity> listKnowledgePoints(Long userid, Long questionId) {
        require(userid, questionId);
        return questionRepo.listKnowledgePoints(userid, questionId);
    }

    public boolean addKnowledgePoint(Long userid, Long questionId, Long knowledgePointId) {
        require(userid, questionId);
        return questionRepo.addKnowledgePoint(questionId, knowledgePointId);
    }

    public boolean removeKnowledgePoint(Long userid, Long questionId, Long knowledgePointId) {
        require(userid, questionId);
        return questionRepo.removeKnowledgePoint(questionId, knowledgePointId);
    }

    // ---------------- 作答历史 ----------------

    public List<AnswerRecordView> listAnswerRecords(Long userid, Long questionId) {
        require(userid, questionId);
        return questionRepo.listAnswerRecords(userid, questionId).stream()
                .map(this::toView)
                .toList();
    }

    // ---------------- 内部 ----------------

    private QuestionEntity require(Long userid, Long questionId) {
        QuestionEntity question = questionRepo.get(userid, questionId);
        if (question == null) {
            throw new NoSuchElementException("题目不存在或不属于当前学生：" + questionId);
        }
        return question;
    }

    private AnswerRecordView toView(AnswerRecordEntity record) {
        return new AnswerRecordView(record.answer_record_id, record.question_id,
                record.review_sheet_question_id, record.source_type,
                record.user_answer, record.score, record.max_score);
    }

    private QuestionContent parseContent(String content) {
        try {
            return new QuestionContent(content);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("题干 JSON 不合法：" + e.getMessage());
        }
    }

    private QuestionContent parseQuietly(String content) {
        try {
            return new QuestionContent(content);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private String json(List<String> values) {
        try {
            return JSON.writeValueAsString(values == null ? List.of() : values);
        } catch (Exception e) {
            throw new IllegalStateException("图片 key 序列化失败", e);
        }
    }
}
