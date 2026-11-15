package com._work.selflearning.mapper;

import java.math.BigDecimal;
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

import com._work.selflearning.entity.ReviewSheetEntity;
import com._work.selflearning.entity.ReviewSheetQuestionEntity;

/**
 * 复习卷域：reviewsheet（卷头）、reviewsheetquestion（卷内题目实例 + 快照）。
 *
 * 快照是历史可读性的唯一来源：题目被删除或修改后，已生成的复习卷仍按快照展示和判分。
 * answer_snapshot 只给服务端判分用，作答端读取题目时不要带出来（见 listReviewSheetQuestions）。
 */
@Mapper
public interface ReviewSheetMapper {

    // ---------------- reviewsheet ----------------

    @Insert("""
        INSERT INTO `reviewsheet`(userid, title, status, question_count, total_score, total_max_score, score_rate)
        VALUES(#{userid}, #{title}, IFNULL(#{status}, 0), IFNULL(#{question_count}, 0),
               IFNULL(#{total_score}, 0), IFNULL(#{total_max_score}, 0), #{score_rate})
        """)
    @Options(useGeneratedKeys = true, keyProperty = "review_sheet_id")
    int newReviewSheet(ReviewSheetEntity entity);

    @Select("""
        SELECT review_sheet_id, userid, title, status, question_count, total_score, total_max_score,
               score_rate, created_at, submitted_at, updated_at
        FROM `reviewsheet`
        WHERE review_sheet_id = #{review_sheet_id} AND userid = #{userid}
        """)
    @Results(id = "reviewSheetResult", value = {
        @Result(column = "review_sheet_id", property = "review_sheet_id"),
        @Result(column = "userid", property = "userid"),
        @Result(column = "title", property = "title"),
        @Result(column = "status", property = "status"),
        @Result(column = "question_count", property = "question_count"),
        @Result(column = "total_score", property = "total_score"),
        @Result(column = "total_max_score", property = "total_max_score"),
        @Result(column = "score_rate", property = "score_rate"),
        @Result(column = "created_at", property = "created_at"),
        @Result(column = "submitted_at", property = "submitted_at"),
        @Result(column = "updated_at", property = "updated_at")
    })
    ReviewSheetEntity getReviewSheet(@Param("userid") Long userid,
                                     @Param("review_sheet_id") Long review_sheet_id);

    /** status 传 null 表示不按状态过滤（0=待作答,1=作答中,2=已提交,3=已作废）。 */
    @Select("""
        <script>
        SELECT review_sheet_id, userid, title, status, question_count, total_score, total_max_score,
               score_rate, created_at, submitted_at, updated_at
        FROM `reviewsheet`
        WHERE userid = #{userid}
        <if test='status != null'> AND status = #{status} </if>
        ORDER BY review_sheet_id DESC
        </script>
        """)
    @ResultMap("reviewSheetResult")
    List<ReviewSheetEntity> listReviewSheets(@Param("userid") Long userid, @Param("status") Integer status);

    /** 只改状态（作答中 / 作废）。提交请用 submitReviewSheet，它同时写分数与提交时间。 */
    @Update("""
        UPDATE `reviewsheet`
        SET status = #{status}
        WHERE review_sheet_id = #{review_sheet_id} AND userid = #{userid}
        """)
    int updateReviewSheetStatus(@Param("userid") Long userid,
                                @Param("review_sheet_id") Long review_sheet_id,
                                @Param("status") Integer status);

    /**
     * 提交复习卷：置为已提交(2)、写入提交时间与总分。
     * score_rate 由 total_score / total_max_score 现算，total_max_score 为 0 时落 NULL，避免除零。
     */
    @Update("""
        UPDATE `reviewsheet`
        SET status = 2,
            submitted_at = NOW(),
            total_score = #{total_score},
            total_max_score = #{total_max_score},
            score_rate = #{total_score} / NULLIF(#{total_max_score}, 0)
        WHERE review_sheet_id = #{review_sheet_id} AND userid = #{userid}
        """)
    int submitReviewSheet(@Param("userid") Long userid,
                          @Param("review_sheet_id") Long review_sheet_id,
                          @Param("total_score") BigDecimal total_score,
                          @Param("total_max_score") BigDecimal total_max_score);

    @Delete("DELETE FROM `reviewsheet` WHERE review_sheet_id = #{review_sheet_id} AND userid = #{userid}")
    int deleteReviewSheet(@Param("userid") Long userid, @Param("review_sheet_id") Long review_sheet_id);

    // ---------------- reviewsheetquestion ----------------

    @Insert("""
        INSERT INTO `reviewsheetquestion`(review_sheet_id, question_id, seq_no,
                                          content_snapshot, image_keys_snapshot, answer_snapshot)
        VALUES(#{review_sheet_id}, #{question_id}, #{seq_no},
               #{content_snapshot}, #{image_keys_snapshot}, #{answer_snapshot})
        """)
    @Options(useGeneratedKeys = true, keyProperty = "review_sheet_question_id")
    int newReviewSheetQuestion(ReviewSheetQuestionEntity entity);

    /**
     * 作答端读取卷内题目：不返回 answer_snapshot，避免把答案发给客户端。
     * 返回实体的 answer_snapshot 恒为 null。
     */
    @Select("""
        SELECT review_sheet_question_id, review_sheet_id, question_id, seq_no,
               content_snapshot, image_keys_snapshot, created_at
        FROM `reviewsheetquestion`
        WHERE review_sheet_id = #{review_sheet_id}
        ORDER BY seq_no
        """)
    @Results(id = "reviewSheetQuestionResult", value = {
        @Result(column = "review_sheet_question_id", property = "review_sheet_question_id"),
        @Result(column = "review_sheet_id", property = "review_sheet_id"),
        @Result(column = "question_id", property = "question_id"),
        @Result(column = "seq_no", property = "seq_no"),
        @Result(column = "content_snapshot", property = "content_snapshot"),
        @Result(column = "image_keys_snapshot", property = "image_keys_snapshot"),
        @Result(column = "created_at", property = "created_at")
    })
    List<ReviewSheetQuestionEntity> listReviewSheetQuestions(@Param("review_sheet_id") Long review_sheet_id);

    /** 判分专用：单题答案快照。 */
    @Select("""
        SELECT answer_snapshot
        FROM `reviewsheetquestion`
        WHERE review_sheet_question_id = #{review_sheet_question_id}
        """)
    String getAnswerSnapshot(@Param("review_sheet_question_id") Long review_sheet_question_id);

    @Delete("DELETE FROM `reviewsheetquestion` WHERE review_sheet_id = #{review_sheet_id}")
    int deleteReviewSheetQuestions(@Param("review_sheet_id") Long review_sheet_id);
}
