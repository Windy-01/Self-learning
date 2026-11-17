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

import com._work.selflearning.entity.LabelStat;
import com._work.selflearning.entity.QuestionTagEntity;
import com._work.selflearning.entity.TagEntity;

/**
 * 标签域：tag（标签名）、questiontag（题目-标签关联）。
 *
 * 标签是学生私有数据，名称只在同一学生内唯一；userid = 0 表示系统预置标签。
 * 读取时同时返回系统标签，写入/修改/删除只允许操作自己的标签。
 */
@Mapper
public interface LabellMapper {

    // ---------------- tag ----------------

    @Insert("INSERT INTO `tag`(userid, name) VALUES(#{userid}, #{name})")
    @Options(useGeneratedKeys = true, keyProperty = "tag_id")
    int newTag(TagEntity entity);

    @Select("""
        SELECT tag_id, userid, name
        FROM `tag`
        WHERE tag_id = #{tag_id} AND (userid = #{userid} OR userid = 0)
        """)
    @Results(id = "tagResult", value = {
        @Result(column = "tag_id", property = "tag_id"),
        @Result(column = "userid", property = "userid"),
        @Result(column = "name", property = "name")
    })
    TagEntity getTag(@Param("userid") Long userid, @Param("tag_id") Long tag_id);

    /** 同名标签查询，用于「新建前判重」或合并标签。 */
    @Select("SELECT tag_id, userid, name FROM `tag` WHERE userid = #{userid} AND name = #{name}")
    @ResultMap("tagResult")
    TagEntity getTagByName(@Param("userid") Long userid, @Param("name") String name);

    /** 当前学生可见的全部标签（自己的 + 系统预置）。 */
    @Select("""
        SELECT tag_id, userid, name
        FROM `tag`
        WHERE userid = #{userid} OR userid = 0
        ORDER BY tag_id
        """)
    @ResultMap("tagResult")
    List<TagEntity> listTags(@Param("userid") Long userid);

    /** 按名称模糊搜索（自己的 + 系统预置），用于标签选择器输入联想。 */
    @Select("""
        SELECT tag_id, userid, name
        FROM `tag`
        WHERE (userid = #{userid} OR userid = 0)
          AND name LIKE CONCAT('%', #{keyword}, '%')
        ORDER BY tag_id
        """)
    @ResultMap("tagResult")
    List<TagEntity> searchTags(@Param("userid") Long userid, @Param("keyword") String keyword);

    /** 某道题挂的标签，用于题目详情展示。 */
    @Select("""
        SELECT t.tag_id, t.userid, t.name
        FROM `tag` t
        JOIN `questiontag` qt ON qt.tag_id = t.tag_id
        JOIN `question` q ON q.question_id = qt.question_id
        WHERE qt.question_id = #{question_id} AND q.userid = #{userid}
        ORDER BY t.tag_id
        """)
    @ResultMap("tagResult")
    List<TagEntity> listTagsByQuestion(@Param("userid") Long userid, @Param("question_id") Long question_id);

    @Update("UPDATE `tag` SET name = #{name} WHERE tag_id = #{tag_id} AND userid = #{userid}")
    int updateTagName(@Param("userid") Long userid,
                      @Param("tag_id") Long tag_id,
                      @Param("name") String name);

    /** 只允许删除自己的标签；系统标签 userid = 0 不会命中。 */
    @Delete("DELETE FROM `tag` WHERE tag_id = #{tag_id} AND userid = #{userid}")
    int deleteTag(@Param("userid") Long userid, @Param("tag_id") Long tag_id);

    // ---------------- questiontag ----------------

    @Insert("INSERT INTO `questiontag`(question_id, tag_id) VALUES(#{question_id}, #{tag_id})")
    int newQuestionTag(QuestionTagEntity entity);

    @Delete("DELETE FROM `questiontag` WHERE question_id = #{question_id} AND tag_id = #{tag_id}")
    int deleteQuestionTag(@Param("question_id") Long question_id, @Param("tag_id") Long tag_id);

    /** 删除题目时的关联清理，避免残留孤儿关联。 */
    @Delete("DELETE FROM `questiontag` WHERE question_id = #{question_id}")
    int deleteQuestionTagsByQuestion(@Param("question_id") Long question_id);

    /** 合并标签或删除标签时的关联清理。 */
    @Delete("DELETE FROM `questiontag` WHERE tag_id = #{tag_id}")
    int deleteQuestionTagsByTag(@Param("tag_id") Long tag_id);

    /** 合并标签：把源标签的题目关联整体迁到目标标签，已存在的关系忽略。 */
    @Insert("""
        INSERT IGNORE INTO `questiontag`(question_id, tag_id)
        SELECT question_id, #{to_tag_id} FROM `questiontag` WHERE tag_id = #{from_tag_id}
        """)
    int moveQuestionTags(@Param("from_tag_id") Long from_tag_id, @Param("to_tag_id") Long to_tag_id);

    /**
     * 每个标签下当前学生的题目数、已作答题目数与通过率。
     *
     * 只统计挂了题目的标签，没有题目的标签不出现在结果里；
     * questionstat 主键是 (userid, question_id)，一题最多一行，所以 LEFT JOIN 不会放大 question_count。
     * 没有任何已评分作答时 score_rate 为 null（NULLIF 防除零），前端据此显示「未练习」而不是 0%。
     */
    @Select("""
        SELECT t.tag_id,
               t.name,
               COUNT(DISTINCT qt.question_id)                              AS question_count,
               COUNT(DISTINCT qs.question_id)                              AS attempted_count,
               SUM(qs.total_score) / NULLIF(SUM(qs.total_max_score), 0)    AS score_rate
        FROM `tag` t
        JOIN `questiontag` qt ON qt.tag_id = t.tag_id
        JOIN `question` q ON q.question_id = qt.question_id AND q.userid = #{userid}
        LEFT JOIN `questionstat` qs ON qs.question_id = qt.question_id AND qs.userid = #{userid}
        WHERE t.userid = #{userid} OR t.userid = 0
        GROUP BY t.tag_id, t.name
        ORDER BY question_count DESC, t.tag_id
        """)
    @Results(id = "labelStatResult", value = {
        @Result(column = "tag_id", property = "tag_id"),
        @Result(column = "name", property = "name"),
        @Result(column = "question_count", property = "question_count"),
        @Result(column = "attempted_count", property = "attempted_count"),
        @Result(column = "score_rate", property = "score_rate")
    })
    List<LabelStat> statistics(@Param("userid") Long userid);
}
