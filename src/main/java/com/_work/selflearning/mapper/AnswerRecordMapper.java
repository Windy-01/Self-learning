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

import com._work.selflearning.entity.AnswerRecordEntity;

/**
 * 作答记录域：answerrecord。
 *
 * 复习卷作答与单题练习作答共用一张表：
 * source_type = 'review_sheet' 时 review_sheet_question_id 必填，其他来源必须为空。
 */
@Mapper
public interface AnswerRecordMapper {

    @Insert("""
        INSERT INTO `answerrecord`(userid, question_id, source_type, review_sheet_question_id,
                                   user_answer, score, max_score)
        VALUES(#{userid}, #{question_id}, IFNULL(#{source_type}, 'question_practice'),
               #{review_sheet_question_id}, #{user_answer}, #{score}, #{max_score})
        """)
    @Options(useGeneratedKeys = true, keyProperty = "answer_record_id")
    int newAnswerRecord(AnswerRecordEntity entity);

    @Select("""
        SELECT answer_record_id, userid, question_id, source_type, review_sheet_question_id,
               user_answer, score, max_score
        FROM `answerrecord`
        WHERE answer_record_id = #{answer_record_id} AND userid = #{userid}
        """)
    @Results(id = "answerRecordResult", value = {
        @Result(column = "answer_record_id", property = "answer_record_id"),
        @Result(column = "userid", property = "userid"),
        @Result(column = "question_id", property = "question_id"),
        @Result(column = "source_type", property = "source_type"),
        @Result(column = "review_sheet_question_id", property = "review_sheet_question_id"),
        @Result(column = "user_answer", property = "user_answer"),
        @Result(column = "score", property = "score"),
        @Result(column = "max_score", property = "max_score")
    })
    AnswerRecordEntity getAnswerRecord(@Param("userid") Long userid,
                                       @Param("answer_record_id") Long answer_record_id);

    /** 某道题的全部作答历史（含复习卷与练习），用于题目详情页的回看。 */
    @Select("""
        SELECT answer_record_id, userid, question_id, source_type, review_sheet_question_id,
               user_answer, score, max_score
        FROM `answerrecord`
        WHERE userid = #{userid} AND question_id = #{question_id}
        ORDER BY answer_record_id DESC
        """)
    @ResultMap("answerRecordResult")
    List<AnswerRecordEntity> listAnswerRecordsByQuestion(@Param("userid") Long userid,
                                                         @Param("question_id") Long question_id);

    /** 一张复习卷的全部作答，按卷内题序返回，用于提交时汇总得分。 */
    @Select("""
        SELECT ar.answer_record_id, ar.userid, ar.question_id, ar.source_type,
               ar.review_sheet_question_id, ar.user_answer, ar.score, ar.max_score
        FROM `answerrecord` ar
        JOIN `reviewsheetquestion` rq ON rq.review_sheet_question_id = ar.review_sheet_question_id
        WHERE rq.review_sheet_id = #{review_sheet_id} AND ar.userid = #{userid}
        ORDER BY rq.seq_no
        """)
    @ResultMap("answerRecordResult")
    List<AnswerRecordEntity> listAnswerRecordsByReviewSheet(@Param("userid") Long userid,
                                                            @Param("review_sheet_id") Long review_sheet_id);

    /** 删除题目时的作答记录清理。 */
    @Delete("DELETE FROM `answerrecord` WHERE userid = #{userid} AND question_id = #{question_id}")
    int deleteAnswerRecordsByQuestion(@Param("userid") Long userid, @Param("question_id") Long question_id);
}
