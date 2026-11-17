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

import com._work.selflearning.entity.KnowledgePointEntity;
import com._work.selflearning.entity.KnowledgeStat;
import com._work.selflearning.entity.QuestionKnowledgePointEntity;

/**
 * 知识点域：knowledgepoint（知识点名）、questionknowledgepoint（题目-知识点关联）。
 *
 * 知识点与标签完全独立：知识点是结构化维度，供学情统计与抽题使用。
 * userid = 0 表示系统预置知识点，读取可见、写入只允许操作自己的。
 */
@Mapper
public interface KnowledgeMapper {

    // ---------------- knowledgepoint ----------------

    @Insert("INSERT INTO `knowledgepoint`(userid, name) VALUES(#{userid}, #{name})")
    @Options(useGeneratedKeys = true, keyProperty = "knowledge_point_id")
    int newKnowledgePoint(KnowledgePointEntity entity);

    @Select("""
        SELECT knowledge_point_id, userid, name
        FROM `knowledgepoint`
        WHERE knowledge_point_id = #{knowledge_point_id} AND (userid = #{userid} OR userid = 0)
        """)
    @Results(id = "knowledgePointResult", value = {
        @Result(column = "knowledge_point_id", property = "knowledge_point_id"),
        @Result(column = "userid", property = "userid"),
        @Result(column = "name", property = "name")
    })
    KnowledgePointEntity getKnowledgePoint(@Param("userid") Long userid,
                                          @Param("knowledge_point_id") Long knowledge_point_id);

    @Select("""
        SELECT knowledge_point_id, userid, name
        FROM `knowledgepoint`
        WHERE userid = #{userid} AND name = #{name}
        """)
    @ResultMap("knowledgePointResult")
    KnowledgePointEntity getKnowledgePointByName(@Param("userid") Long userid, @Param("name") String name);

    /** 当前学生可见的全部知识点（自己的 + 系统预置）。 */
    @Select("""
        SELECT knowledge_point_id, userid, name
        FROM `knowledgepoint`
        WHERE userid = #{userid} OR userid = 0
        ORDER BY knowledge_point_id
        """)
    @ResultMap("knowledgePointResult")
    List<KnowledgePointEntity> listKnowledgePoints(@Param("userid") Long userid);

    /** 只取当前学生自己创建的知识点，不含系统预置。 */
    @Select("""
        SELECT knowledge_point_id, userid, name
        FROM `knowledgepoint`
        WHERE userid = #{userid}
        ORDER BY knowledge_point_id
        """)
    @ResultMap("knowledgePointResult")
    List<KnowledgePointEntity> listOwnKnowledgePoints(@Param("userid") Long userid);

    /** 按名称模糊搜索（自己的 + 系统预置），用于知识点选择器输入联想。 */
    @Select("""
        SELECT knowledge_point_id, userid, name
        FROM `knowledgepoint`
        WHERE (userid = #{userid} OR userid = 0)
          AND name LIKE CONCAT('%', #{keyword}, '%')
        ORDER BY knowledge_point_id
        """)
    @ResultMap("knowledgePointResult")
    List<KnowledgePointEntity> searchKnowledgePoints(@Param("userid") Long userid,
                                                     @Param("keyword") String keyword);

    /** 某道题挂的知识点。 */
    @Select("""
        SELECT kp.knowledge_point_id, kp.userid, kp.name
        FROM `knowledgepoint` kp
        JOIN `questionknowledgepoint` qkp ON qkp.knowledge_point_id = kp.knowledge_point_id
        JOIN `question` q ON q.question_id = qkp.question_id
        WHERE qkp.question_id = #{question_id} AND q.userid = #{userid}
        ORDER BY kp.knowledge_point_id
        """)
    @ResultMap("knowledgePointResult")
    List<KnowledgePointEntity> listKnowledgePointsByQuestion(@Param("userid") Long userid,
                                                             @Param("question_id") Long question_id);

    @Update("""
        UPDATE `knowledgepoint`
        SET name = #{name}
        WHERE knowledge_point_id = #{knowledge_point_id} AND userid = #{userid}
        """)
    int updateKnowledgePointName(@Param("userid") Long userid,
                                 @Param("knowledge_point_id") Long knowledge_point_id,
                                 @Param("name") String name);

    @Delete("DELETE FROM `knowledgepoint` WHERE knowledge_point_id = #{knowledge_point_id} AND userid = #{userid}")
    int deleteKnowledgePoint(@Param("userid") Long userid,
                             @Param("knowledge_point_id") Long knowledge_point_id);

    // ---------------- questionknowledgepoint ----------------

    @Insert("""
        INSERT INTO `questionknowledgepoint`(question_id, knowledge_point_id)
        VALUES(#{question_id}, #{knowledge_point_id})
        """)
    int newQuestionKnowledgePoint(QuestionKnowledgePointEntity entity);

    @Delete("""
        DELETE FROM `questionknowledgepoint`
        WHERE question_id = #{question_id} AND knowledge_point_id = #{knowledge_point_id}
        """)
    int deleteQuestionKnowledgePoint(@Param("question_id") Long question_id,
                                     @Param("knowledge_point_id") Long knowledge_point_id);

    /** 删除题目时的关联清理。 */
    @Delete("DELETE FROM `questionknowledgepoint` WHERE question_id = #{question_id}")
    int deleteQuestionKnowledgePointsByQuestion(@Param("question_id") Long question_id);

    /** 删除知识点时的关联清理。 */
    @Delete("DELETE FROM `questionknowledgepoint` WHERE knowledge_point_id = #{knowledge_point_id}")
    int deleteQuestionKnowledgePointsByKnowledgePoint(@Param("knowledge_point_id") Long knowledge_point_id);

    // ---------------- 聚合 ----------------

    /**
     * 知识点掌握度：按知识点汇总当前学生的题目数、已评分作答次数与累计得分。
     *
     * 只统计当前学生的题目（q.userid）与该学生的统计行（qs.userid），
     * 没有作答记录的知识点也会出现，score_rate 为 null 表示还没做过。
     *
     * 注意：ORDER BY 里必须重复聚合表达式，不能写别名 score_rate —— 别名与 questionstat.score_rate
     * 同名列冲突时，表达式内（score_rate IS NULL）会解析成 qs.score_rate 列，
     * 在 only_full_group_by 下直接报 "not in GROUP BY clause"。
     */
    @Select("""
        SELECT kp.knowledge_point_id,
               kp.name,
               COUNT(DISTINCT qkp.question_id)                                AS question_count,
               IFNULL(SUM(qs.attempt_count), 0)                               AS attempt_count,
               IFNULL(SUM(qs.total_score), 0)                                 AS total_score,
               IFNULL(SUM(qs.total_max_score), 0)                             AS total_max_score,
               SUM(qs.total_score) / NULLIF(SUM(qs.total_max_score), 0)       AS score_rate
        FROM `knowledgepoint` kp
        JOIN `questionknowledgepoint` qkp ON qkp.knowledge_point_id = kp.knowledge_point_id
        JOIN `question` q ON q.question_id = qkp.question_id AND q.userid = #{userid}
        LEFT JOIN `questionstat` qs ON qs.question_id = qkp.question_id AND qs.userid = #{userid}
        WHERE kp.userid = #{userid} OR kp.userid = 0
        GROUP BY kp.knowledge_point_id, kp.name
        ORDER BY SUM(qs.total_score) / NULLIF(SUM(qs.total_max_score), 0) IS NULL,
                 SUM(qs.total_score) / NULLIF(SUM(qs.total_max_score), 0) ASC
        """)
    @Results(id = "knowledgeStatResult", value = {
        @Result(column = "knowledge_point_id", property = "knowledge_point_id"),
        @Result(column = "name", property = "name"),
        @Result(column = "question_count", property = "question_count"),
        @Result(column = "attempt_count", property = "attempt_count"),
        @Result(column = "total_score", property = "total_score"),
        @Result(column = "total_max_score", property = "total_max_score"),
        @Result(column = "score_rate", property = "score_rate")
    })
    List<KnowledgeStat> statistics(@Param("userid") Long userid);
}
