package com._work.selflearning.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Result;
import org.apache.ibatis.annotations.ResultMap;
import org.apache.ibatis.annotations.Results;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import com._work.selflearning.entity.LearningStat;
import com._work.selflearning.entity.QuestionAnswerEntity;
import com._work.selflearning.entity.QuestionBatchEntity;
import com._work.selflearning.entity.QuestionEntity;

/**
 * 题目域：question（题干）、questionanswer（答案）、questionbatch（上传批次）。
 *
 * 约定：
 * 1. 所有按题目读写的语句都带 userid 条件，防止不同学生数据串联；
 * 2. 实体字段是下划线命名，而全局开启了 map-underscore-to-camel-case，
 *    自动映射会把 question_id 转成 questionId 导致映射不上，因此每个实体显式声明一次 @Results。
 */
@Mapper
public interface QuestionMapper {

    // ---------------- question ----------------

    @Insert("""
        INSERT INTO `question`(userid, source_batch_id, content, image_keys, status, source)
        VALUES(#{userid}, #{source_batch_id}, #{content}, #{image_keys},
               IFNULL(#{status}, 'unresolved'), #{source})
        """)
    @Options(useGeneratedKeys = true, keyProperty = "question_id")
    int newQuestion(QuestionEntity entity);

    @Select("""
        SELECT question_id, userid, source_batch_id, content, image_keys, status, source, created_at, updated_at
        FROM `question`
        WHERE question_id = #{question_id} AND userid = #{userid}
        """)
    @Results(id = "questionResult", value = {
        @Result(column = "question_id", property = "question_id"),
        @Result(column = "userid", property = "userid"),
        @Result(column = "source_batch_id", property = "source_batch_id"),
        @Result(column = "content", property = "content"),
        @Result(column = "image_keys", property = "image_keys"),
        @Result(column = "status", property = "status"),
        @Result(column = "source", property = "source"),
        @Result(column = "created_at", property = "created_at"),
        @Result(column = "updated_at", property = "updated_at")
    })
    QuestionEntity getQuestion(@Param("userid") Long userid, @Param("question_id") Long question_id);

    /** 按学生列出题目；status 传 null 表示不按解决状态过滤。 */
    @Select("""
        <script>
        SELECT question_id, userid, source_batch_id, content, image_keys, status, source, created_at, updated_at
        FROM `question`
        WHERE userid = #{userid}
        <if test='status != null'> AND status = #{status} </if>
        ORDER BY question_id DESC
        </script>
        """)
    @ResultMap("questionResult")
    List<QuestionEntity> listQuestions(@Param("userid") Long userid, @Param("status") String status);

    /** 一次上传/导入批次内的全部题目，按生成顺序返回。 */
    @Select("""
        SELECT question_id, userid, source_batch_id, content, image_keys, status, source, created_at, updated_at
        FROM `question`
        WHERE userid = #{userid} AND source_batch_id = #{source_batch_id}
        ORDER BY question_id
        """)
    @ResultMap("questionResult")
    List<QuestionEntity> listQuestionsByBatch(@Param("userid") Long userid,
                                              @Param("source_batch_id") Long source_batch_id);

    /**
     * 复习卷抽题：按标签/知识点筛选当前学生的题目，得分率低的优先，没做过的排在做过之后。
     * tag_id / knowledge_point_id 传 null 表示不按该维度过滤。
     */
    @Select("""
        <script>
        SELECT q.question_id, q.userid, q.source_batch_id, q.content, q.image_keys, q.status,
               q.source, q.created_at, q.updated_at
        FROM `question` q
        LEFT JOIN `questionstat` qs ON qs.question_id = q.question_id AND qs.userid = #{userid}
        WHERE q.userid = #{userid}
        <if test='tag_id != null'>
            AND EXISTS (SELECT 1 FROM `questiontag` qt
                        WHERE qt.question_id = q.question_id AND qt.tag_id = #{tag_id})
        </if>
        <if test='knowledge_point_id != null'>
            AND EXISTS (SELECT 1 FROM `questionknowledgepoint` qkp
                        WHERE qkp.question_id = q.question_id
                          AND qkp.knowledge_point_id = #{knowledge_point_id})
        </if>
        ORDER BY qs.score_rate IS NULL, qs.score_rate ASC, q.question_id DESC
        LIMIT #{limit}
        </script>
        """)
    @ResultMap("questionResult")
    List<QuestionEntity> listQuestionsForReview(@Param("userid") Long userid,
                                                @Param("tag_id") Long tag_id,
                                                @Param("knowledge_point_id") Long knowledge_point_id,
                                                @Param("limit") Integer limit);

    /** 全字段更新题目；created_at 不覆盖。 */
    @Update("""
        UPDATE `question`
        SET source_batch_id = #{source_batch_id},
            content = #{content},
            image_keys = #{image_keys},
            status = IFNULL(#{status}, status),
            source = #{source}
        WHERE question_id = #{question_id} AND userid = #{userid}
        """)
    int updateQuestion(QuestionEntity entity);

    /** 只切换解决状态（未解决/已解决）。 */
    @Update("""
        UPDATE `question`
        SET status = #{status}
        WHERE question_id = #{question_id} AND userid = #{userid}
        """)
    int updateQuestionStatus(@Param("userid") Long userid,
                             @Param("question_id") Long question_id,
                             @Param("status") String status);

    @Delete("DELETE FROM `question` WHERE question_id = #{question_id} AND userid = #{userid}")
    int deleteQuestion(@Param("userid") Long userid, @Param("question_id") Long question_id);

    // ---------------- questionanswer ----------------

    @Insert("""
        INSERT INTO `questionanswer`(question_id, content, image_keys, version)
        VALUES(#{question_id}, #{content}, #{image_keys}, IFNULL(#{version}, 1))
        """)
    int newQuestionAnswer(QuestionAnswerEntity entity);

    @Select("""
        SELECT question_id, content, image_keys, version, created_at, updated_at
        FROM `questionanswer`
        WHERE question_id = #{question_id}
        """)
    @Results(id = "questionAnswerResult", value = {
        @Result(column = "question_id", property = "question_id"),
        @Result(column = "content", property = "content"),
        @Result(column = "image_keys", property = "image_keys"),
        @Result(column = "version", property = "version"),
        @Result(column = "created_at", property = "created_at"),
        @Result(column = "updated_at", property = "updated_at")
    })
    QuestionAnswerEntity getQuestionAnswer(@Param("question_id") Long question_id);

    /** 批量取答案，生成复习卷写快照时用，避免逐题查询。 */
    @Select("""
        <script>
        SELECT question_id, content, image_keys, version, created_at, updated_at
        FROM `questionanswer`
        WHERE question_id IN
        <foreach collection="question_ids" item="id" open="(" separator="," close=")">#{id}</foreach>
        </script>
        """)
    @ResultMap("questionAnswerResult")
    List<QuestionAnswerEntity> listQuestionAnswers(@Param("question_ids") List<Long> question_ids);

    /** 覆盖答案内容并把 version 自增，便于判断答案是否在复习卷生成后被改过。 */
    @Update("""
        UPDATE `questionanswer`
        SET content = #{content},
            image_keys = #{image_keys},
            version = version + 1
        WHERE question_id = #{question_id}
        """)
    int updateQuestionAnswer(QuestionAnswerEntity entity);

    @Delete("DELETE FROM `questionanswer` WHERE question_id = #{question_id}")
    int deleteQuestionAnswer(@Param("question_id") Long question_id);

    // ---------------- questionbatch ----------------

    @Insert("""
        INSERT INTO `questionbatch`(userid, source_name, source_type, original_image_keys)
        VALUES(#{userid}, #{source_name}, IFNULL(#{source_type}, 'photo'), #{original_image_keys})
        """)
    @Options(useGeneratedKeys = true, keyProperty = "source_batch_id")
    int newQuestionBatch(QuestionBatchEntity entity);

    @Select("""
        SELECT source_batch_id, userid, source_name, source_type, original_image_keys, created_at
        FROM `questionbatch`
        WHERE source_batch_id = #{source_batch_id} AND userid = #{userid}
        """)
    @Results(id = "questionBatchResult", value = {
        @Result(column = "source_batch_id", property = "source_batch_id"),
        @Result(column = "userid", property = "userid"),
        @Result(column = "source_name", property = "source_name"),
        @Result(column = "source_type", property = "source_type"),
        @Result(column = "original_image_keys", property = "original_image_keys"),
        @Result(column = "created_at", property = "created_at")
    })
    QuestionBatchEntity getQuestionBatch(@Param("userid") Long userid,
                                         @Param("source_batch_id") Long source_batch_id);

    @Select("""
        SELECT source_batch_id, userid, source_name, source_type, original_image_keys, created_at
        FROM `questionbatch`
        WHERE userid = #{userid}
        ORDER BY source_batch_id DESC
        """)
    @ResultMap("questionBatchResult")
    List<QuestionBatchEntity> listQuestionBatches(@Param("userid") Long userid);

    @Update("""
        UPDATE `questionbatch`
        SET source_name = #{source_name},
            source_type = IFNULL(#{source_type}, source_type),
            original_image_keys = #{original_image_keys}
        WHERE source_batch_id = #{source_batch_id} AND userid = #{userid}
        """)
    int updateQuestionBatch(QuestionBatchEntity entity);

    /** 批次删除只删批次记录；question.source_batch_id 允许悬空，题目本身不受影响。 */
    @Delete("DELETE FROM `questionbatch` WHERE source_batch_id = #{source_batch_id} AND userid = #{userid}")
    int deleteQuestionBatch(@Param("userid") Long userid, @Param("source_batch_id") Long source_batch_id);

    // ---------------- 聚合 ----------------

    /**
     * 学情总览：题目总数、已解决/未解决、已作答题目数、作答次数与总体得分率。
     *
     * questionstat 主键是 (userid, question_id)，一题最多一行，所以 LEFT JOIN 不会让 COUNT(*) 变大。
     * 一个题目都没有时仍返回一行：计数为 0，score_rate 为 null。
     */
    @Select("""
        SELECT COUNT(*)                                                             AS total_questions,
               IFNULL(SUM(CASE WHEN q.status = 'resolved'   THEN 1 ELSE 0 END), 0)  AS resolved_count,
               IFNULL(SUM(CASE WHEN q.status = 'unresolved' THEN 1 ELSE 0 END), 0)  AS unresolved_count,
               COUNT(qs.question_id)                                                AS attempted_questions,
               IFNULL(SUM(qs.attempt_count), 0)                                     AS attempt_count,
               IFNULL(SUM(qs.total_score), 0)                                       AS total_score,
               IFNULL(SUM(qs.total_max_score), 0)                                   AS total_max_score,
               SUM(qs.total_score) / NULLIF(SUM(qs.total_max_score), 0)             AS score_rate
        FROM `question` q
        LEFT JOIN `questionstat` qs ON qs.question_id = q.question_id AND qs.userid = #{userid}
        WHERE q.userid = #{userid}
        """)
    @Results(id = "learningStatResult", value = {
        @Result(column = "total_questions", property = "total_questions"),
        @Result(column = "resolved_count", property = "resolved_count"),
        @Result(column = "unresolved_count", property = "unresolved_count"),
        @Result(column = "attempted_questions", property = "attempted_questions"),
        @Result(column = "attempt_count", property = "attempt_count"),
        @Result(column = "total_score", property = "total_score"),
        @Result(column = "total_max_score", property = "total_max_score"),
        @Result(column = "score_rate", property = "score_rate")
    })
    LearningStat learningStatistics(@Param("userid") Long userid);
}
