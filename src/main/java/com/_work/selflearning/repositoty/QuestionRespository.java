package com._work.selflearning.repositoty;

import java.io.InputStream;
import java.math.BigDecimal;
import java.util.List;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import com._work.selflearning.entity.AnswerRecordEntity;
import com._work.selflearning.entity.KnowledgePointEntity;
import com._work.selflearning.entity.LearningStat;
import com._work.selflearning.entity.QuestionAnswerEntity;
import com._work.selflearning.entity.QuestionBatchEntity;
import com._work.selflearning.entity.QuestionContent;
import com._work.selflearning.entity.QuestionEntity;
import com._work.selflearning.entity.QuestionKnowledgePointEntity;
import com._work.selflearning.entity.QuestionStatEntity;
import com._work.selflearning.entity.QuestionTagEntity;
import com._work.selflearning.entity.SearchSyncEntity;
import com._work.selflearning.entity.TagEntity;
import com._work.selflearning.mapper.AnswerRecordMapper;
import com._work.selflearning.mapper.KnowledgeMapper;
import com._work.selflearning.mapper.LabellMapper;
import com._work.selflearning.mapper.QuestionMapper;
import com._work.selflearning.mapper.QuestionStatMapper;
import com._work.selflearning.mapper.SearchSyncMapper;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.extern.slf4j.Slf4j;

/**
 * 题目域数据访问：MySQL 为真源，同时负责 ES 索引与 MinIO 图片的协同。
 *
 * 三条原则（对应 doc/数据库设计.md「存储职责与索引同步」）：
 * 1. MySQL 写操作在本类的事务内完成；
 * 2. ES / MinIO 的变更放在**事务提交之后**执行，避免回滚后留下脏索引或已删的图片；
 * 3. ES 同步失败只记 searchsync 待重试，不影响已提交的题目数据。
 */
@Slf4j
@Repository
public class QuestionRespository {
    private final QuestionMapper questionMapper;
    private final LabellMapper labelMapper;
    private final KnowledgeMapper knowledgeMapper;
    private final AnswerRecordMapper answerRecordMapper;
    private final QuestionStatMapper questionStatMapper;
    private final SearchSyncMapper searchSyncMapper;
    private final ESRepo esRepo;
    private final MinioRepo minioRepo;
    /** Spring Boot 4 只把 Jackson 3 注册成 bean，这里处理的是库里的 JSON 字符串，沿用 Jackson 2（与 QuestionContent 一致）。 */
    private static final ObjectMapper JSON = new ObjectMapper();
    /**
     * 提交后回调里写库必须显式开新事务：此时连接仍绑在已提交的事务上（autocommit 还是 false），
     * 直接调 mapper 的 INSERT 没有事务管理器负责提交，可能被静默丢弃。
     */
    private final TransactionTemplate requiresNew;

    public QuestionRespository(QuestionMapper questionMapper,
                               LabellMapper labelMapper,
                               KnowledgeMapper knowledgeMapper,
                               AnswerRecordMapper answerRecordMapper,
                               QuestionStatMapper questionStatMapper,
                               SearchSyncMapper searchSyncMapper,
                               ESRepo esRepo,
                               MinioRepo minioRepo,
                               PlatformTransactionManager transactionManager) {
        this.questionMapper = questionMapper;
        this.labelMapper = labelMapper;
        this.knowledgeMapper = knowledgeMapper;
        this.answerRecordMapper = answerRecordMapper;
        this.questionStatMapper = questionStatMapper;
        this.searchSyncMapper = searchSyncMapper;
        this.esRepo = esRepo;
        this.minioRepo = minioRepo;
        this.requiresNew = new TransactionTemplate(transactionManager);
        this.requiresNew.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    // ---------------- 图片 ----------------

    /** 上传题干图片，返回要落库的 object key。 */
    public String saveImage(InputStream in, long size, String contentType, String originalFilename)
            throws Exception {
        return minioRepo.saveQuestionImage(in, size, contentType, originalFilename);
    }

    /** 上传答案/解析图片，返回 object key。 */
    public String saveAnswerImage(InputStream in, long size, String contentType, String originalFilename)
            throws Exception {
        return minioRepo.saveAnswerImage(in, size, contentType, originalFilename);
    }

    /** 上传批次的原始试卷图片，返回 object key。 */
    public String saveBatchImage(InputStream in, long size, String contentType, String originalFilename)
            throws Exception {
        return minioRepo.saveBatchImage(in, size, contentType, originalFilename);
    }

    /** 把 image_keys 的 JSON 数组转成可直接给前端的预签名 URL 列表。 */
    public List<String> imageUrls(String imageKeysJson) throws Exception {
        return minioRepo.getPresignedUrls(imageKeys(imageKeysJson));
    }

    /** 单个 object key 换预签名 URL。 */
    public String imageUrl(String key) throws Exception {
        return minioRepo.getPresignedUrl(key);
    }

    // ---------------- 上传批次 ----------------

    @Transactional
    public Long createBatch(QuestionBatchEntity batch) {
        questionMapper.newQuestionBatch(batch);
        return batch.source_batch_id;
    }

    public QuestionBatchEntity getBatch(Long userid, Long batchId) {
        return questionMapper.getQuestionBatch(userid, batchId);
    }

    public List<QuestionBatchEntity> listBatches(Long userid) {
        return questionMapper.listQuestionBatches(userid);
    }

    // ---------------- 题目 ----------------

    /**
     * 新建题目（可选带答案），同一事务内落库；提交后再同步 ES。
     * question 需要调用方填好 userid 与 content。
     */
    @Transactional
    public Long create(QuestionEntity question, QuestionAnswerEntity answer) {
        if (question.userid == null) {
            throw new IllegalArgumentException("题目必须归属某个学生");
        }
        questionMapper.newQuestion(question);
        if (answer != null) {
            answer.question_id = question.question_id;
            questionMapper.newQuestionAnswer(answer);
        }
        Long questionId = question.question_id;
        Long userid = question.userid;
        String content = question.content;
        afterCommit(() -> syncUpsert(userid, questionId, content));
        return questionId;
    }

    public QuestionEntity get(Long userid, Long questionId) {
        return questionMapper.getQuestion(userid, questionId);
    }

    public QuestionAnswerEntity getAnswer(Long questionId) {
        return questionMapper.getQuestionAnswer(questionId);
    }

    /**
     * 保存答案：没有就插入，有就覆盖并让 version 自增。
     * imageKeysJson 传 null 表示保留原图片，只有显式传空数组才是清空。
     */
    @Transactional
    public void saveAnswer(Long questionId, String content, String imageKeysJson) {
        QuestionAnswerEntity existing = questionMapper.getQuestionAnswer(questionId);
        QuestionAnswerEntity answer = new QuestionAnswerEntity();
        answer.question_id = questionId;
        answer.content = content;
        answer.image_keys = imageKeysJson != null
                ? imageKeysJson
                : (existing == null ? null : existing.image_keys);
        if (existing == null) {
            questionMapper.newQuestionAnswer(answer);
        } else {
            questionMapper.updateQuestionAnswer(answer);
        }
    }

    /** status 传 null 表示不按解决状态过滤。 */
    public List<QuestionEntity> list(Long userid, String status) {
        return questionMapper.listQuestions(userid, blankToNull(status));
    }

    public List<QuestionEntity> listByBatch(Long userid, Long batchId) {
        return questionMapper.listQuestionsByBatch(userid, batchId);
    }

    /** 全量更新题目；调用方必须先查出来再改，避免把可空字段误清空。 */
    @Transactional
    public int update(QuestionEntity question) {
        int rows = questionMapper.updateQuestion(question);
        if (rows > 0) {
            Long questionId = question.question_id;
            Long userid = question.userid;
            String content = question.content;
            afterCommit(() -> syncUpsert(userid, questionId, content));
        }
        return rows;
    }

    /** 只切解决状态；status 不进 ES 文档，所以不触发索引同步。 */
    @Transactional
    public int updateStatus(Long userid, Long questionId, String status) {
        return questionMapper.updateQuestionStatus(userid, questionId, status);
    }

    /**
     * 删除题目：同一事务内清掉答案、标签关联、知识点关联、该学生的作答记录和统计，
     * 提交后再删 ES 文档与 MinIO 图片（图片删除失败只记日志，不阻断业务）。
     */
    @Transactional
    public boolean delete(Long userid, Long questionId) {
        QuestionEntity question = questionMapper.getQuestion(userid, questionId);
        if (question == null) {
            return false;
        }
        List<String> imageKeys = imageKeys(question.image_keys);

        questionMapper.deleteQuestionAnswer(questionId);
        labelMapper.deleteQuestionTagsByQuestion(questionId);
        knowledgeMapper.deleteQuestionKnowledgePointsByQuestion(questionId);
        answerRecordMapper.deleteAnswerRecordsByQuestion(userid, questionId);
        questionStatMapper.deleteQuestionStatsByQuestion(questionId);
        questionMapper.deleteQuestion(userid, questionId);

        afterCommit(() -> {
            minioRepo.deleteAll(imageKeys);
            syncDelete(questionId);
        });
        return true;
    }

    // ---------------- 搜索 ----------------

    /** 走 ES 搜索，强制按 userid 过滤。 */
    public ESRepo.SearchResult search(Long userid, String keyword, int page, int size) throws Exception {
        return esRepo.search(userid, keyword, page, size);
    }

    // ---------------- 抽题与单题作答 ----------------

    /**
     * 复习卷抽题：按标签/知识点筛选当前学生的题目，得分率低的优先，没做过的排在做过之后。
     * tagId / knowledgePointId 传 null 表示不按该维度过滤；limit <= 0 取 10。
     */
    public List<QuestionEntity> pickQuestions(Long userid, Long tagId, Long knowledgePointId, int limit) {
        return questionMapper.listQuestionsForReview(userid, tagId, knowledgePointId,
                limit <= 0 ? 10 : limit);
    }

    /**
     * 单题练习作答：写作答记录，已评分时同时累加 questionstat。
     * 非复习卷来源，review_sheet_question_id 必须为空（库里有 CHECK 约束）。
     */
    @Transactional
    public Long recordPracticeAnswer(Long userid, Long questionId, String userAnswer,
                                     BigDecimal score, BigDecimal maxScore) {
        if (userid == null || questionId == null) {
            throw new IllegalArgumentException("作答必须指定学生与题目");
        }
        boolean scored = score != null;
        if (scored != (maxScore != null)) {
            throw new IllegalArgumentException("得分与满分必须同时为空或同时有值");
        }
        if (scored && (maxScore.signum() <= 0 || score.signum() < 0 || score.compareTo(maxScore) > 0)) {
            throw new IllegalArgumentException("得分必须在 0 到满分之间");
        }
        AnswerRecordEntity record = new AnswerRecordEntity();
        record.userid = userid;
        record.question_id = questionId;
        record.source_type = "question_practice";
        record.review_sheet_question_id = null;
        record.user_answer = userAnswer;
        record.score = score;
        record.max_score = maxScore;
        answerRecordMapper.newAnswerRecord(record);
        if (scored) {
            questionStatMapper.upsertQuestionStat(userid, questionId, score, maxScore);
        }
        return record.answer_record_id;
    }

    // ---------------- 标签关联 ----------------

    public List<TagEntity> listTags(Long userid, Long questionId) {
        return labelMapper.listTagsByQuestion(userid, questionId);
    }

    /** 重复挂同一个标签视为成功（唯一键冲突不报错）。 */
    @Transactional
    public boolean addTag(Long questionId, Long tagId) {
        QuestionTagEntity relation = new QuestionTagEntity();
        relation.question_id = questionId;
        relation.tag_id = tagId;
        try {
            labelMapper.newQuestionTag(relation);
            return true;
        } catch (DuplicateKeyException e) {
            return true;
        }
    }

    @Transactional
    public boolean removeTag(Long questionId, Long tagId) {
        return labelMapper.deleteQuestionTag(questionId, tagId) > 0;
    }

    // ---------------- 知识点关联 ----------------

    public List<KnowledgePointEntity> listKnowledgePoints(Long userid, Long questionId) {
        return knowledgeMapper.listKnowledgePointsByQuestion(userid, questionId);
    }

    /** 重复挂同一个知识点视为成功（唯一键冲突不报错）。 */
    @Transactional
    public boolean addKnowledgePoint(Long questionId, Long knowledgePointId) {
        QuestionKnowledgePointEntity relation = new QuestionKnowledgePointEntity();
        relation.question_id = questionId;
        relation.knowledge_point_id = knowledgePointId;
        try {
            knowledgeMapper.newQuestionKnowledgePoint(relation);
            return true;
        } catch (DuplicateKeyException e) {
            return true;
        }
    }

    @Transactional
    public boolean removeKnowledgePoint(Long questionId, Long knowledgePointId) {
        return knowledgeMapper.deleteQuestionKnowledgePoint(questionId, knowledgePointId) > 0;
    }

    // ---------------- 作答与统计 ----------------

    public List<AnswerRecordEntity> listAnswerRecords(Long userid, Long questionId) {
        return answerRecordMapper.listAnswerRecordsByQuestion(userid, questionId);
    }

    public QuestionStatEntity getStat(Long userid, Long questionId) {
        return questionStatMapper.getQuestionStat(userid, questionId);
    }

    /** 学情总览聚合（题目 + 统计两表），供统计接口使用。 */
    public LearningStat learningStatistics(Long userid) {
        return questionMapper.learningStatistics(userid);
    }

    // ---------------- 内部 ----------------

    /** 事务提交后同步 ES；成功则清掉该题遗留的待重试记录，失败则记录待重试任务，不抛给调用方。 */
    private void syncUpsert(Long userid, Long questionId, String contentJson) {
        try {
            QuestionContent content = new QuestionContent(contentJson);
            content.setQuestion_id(questionId);
            content.setUserid(userid);
            esRepo.upload(content);
            // 索引已是最新内容，之前积压的 pending/failed 行再重放只会写入旧数据
            requiresNew.executeWithoutResult(status ->
                    searchSyncMapper.deleteSearchSyncsByQuestion(questionId));
        } catch (Exception e) {
            log.warn("ES 索引同步失败 question_id={} 原因={}", questionId, e.getMessage());
            enqueueSync(questionId, "upsert", e.getMessage());
        }
    }

    private void syncDelete(Long questionId) {
        try {
            esRepo.delete(String.valueOf(questionId));
            requiresNew.executeWithoutResult(status ->
                    searchSyncMapper.deleteSearchSyncsByQuestion(questionId));
        } catch (Exception e) {
            log.warn("ES 文档删除失败 question_id={} 原因={}", questionId, e.getMessage());
            enqueueSync(questionId, "delete", e.getMessage());
        }
    }

    private void enqueueSync(Long questionId, String operation, String error) {
        try {
            SearchSyncEntity sync = new SearchSyncEntity();
            sync.question_id = questionId;
            sync.operation = operation;
            sync.last_error = error;
            requiresNew.executeWithoutResult(status -> searchSyncMapper.newSearchSync(sync));
        } catch (Exception e) {
            log.error("写入 searchsync 失败 question_id={} operation={}", questionId, operation, e);
        }
    }

    /** 有事务就挂到提交之后执行，没有事务（如单测直调）就立即执行。 */
    private static void afterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }

    /** 解析 image_keys JSON 数组；脏数据只记日志并当作没有图片。 */
    private List<String> imageKeys(String imageKeysJson) {
        if (imageKeysJson == null || imageKeysJson.isBlank()) {
            return List.of();
        }
        try {
            List<String> keys = JSON.readValue(imageKeysJson, new TypeReference<List<String>>() {
            });
            return keys == null ? List.of() : keys;
        } catch (Exception e) {
            log.warn("image_keys 解析失败，按无图片处理：{}", imageKeysJson);
            return List.of();
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
