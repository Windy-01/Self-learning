package com._work.selflearning.mapper;

import java.math.BigDecimal;
import java.util.List;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Result;
import org.apache.ibatis.annotations.ResultMap;
import org.apache.ibatis.annotations.Results;
import org.apache.ibatis.annotations.Select;

import com._work.selflearning.entity.QuestionStatEntity;

/**
 * 题目统计域：questionstat，主键 (userid, question_id)。
 *
 * 只累计 score 与 max_score 同时不为空的作答记录；score_rate = total_score / total_max_score。
 * 统计是作答记录的聚合结果，不写回 question 主表。
 */
@Mapper
public interface QuestionStatMapper {

    /**
     * 累加一次已评分作答：首次作答插入，之后按主键累加。
     * MySQL 的 ON DUPLICATE KEY UPDATE 按书写顺序求值，所以 score_rate 放在最后能用到已累加的分子分母。
     * 这里不用 VALUES() 函数（8.0.20 起已废弃），直接复用参数。
     */
    @Insert("""
        INSERT INTO `questionstat`(userid, question_id, attempt_count, total_score, total_max_score, score_rate)
        VALUES(#{userid}, #{question_id}, 1, #{score}, #{max_score}, #{score} / NULLIF(#{max_score}, 0))
        ON DUPLICATE KEY UPDATE
            attempt_count = attempt_count + 1,
            total_score = total_score + #{score},
            total_max_score = total_max_score + #{max_score},
            score_rate = total_score / NULLIF(total_max_score, 0)
        """)
    int upsertQuestionStat(@Param("userid") Long userid,
                           @Param("question_id") Long question_id,
                           @Param("score") BigDecimal score,
                           @Param("max_score") BigDecimal max_score);

    @Select("""
        SELECT userid, question_id, attempt_count, total_score, total_max_score, score_rate, updated_at
        FROM `questionstat`
        WHERE userid = #{userid} AND question_id = #{question_id}
        """)
    @Results(id = "questionStatResult", value = {
        @Result(column = "userid", property = "userid"),
        @Result(column = "question_id", property = "question_id"),
        @Result(column = "attempt_count", property = "attempt_count"),
        @Result(column = "total_score", property = "total_score"),
        @Result(column = "total_max_score", property = "total_max_score"),
        @Result(column = "score_rate", property = "score_rate"),
        @Result(column = "updated_at", property = "updated_at")
    })
    QuestionStatEntity getQuestionStat(@Param("userid") Long userid, @Param("question_id") Long question_id);

    /** 学生的全部题目统计，按得分率升序（薄弱题在前）。 */
    @Select("""
        SELECT userid, question_id, attempt_count, total_score, total_max_score, score_rate, updated_at
        FROM `questionstat`
        WHERE userid = #{userid}
        ORDER BY score_rate ASC, attempt_count DESC
        """)
    @ResultMap("questionStatResult")
    List<QuestionStatEntity> listQuestionStats(@Param("userid") Long userid);

    @Delete("DELETE FROM `questionstat` WHERE userid = #{userid} AND question_id = #{question_id}")
    int deleteQuestionStat(@Param("userid") Long userid, @Param("question_id") Long question_id);

    /** 删除题目时清理该题在所有学生下的统计（题目删除前必须执行）。 */
    @Delete("DELETE FROM `questionstat` WHERE question_id = #{question_id}")
    int deleteQuestionStatsByQuestion(@Param("question_id") Long question_id);
}
