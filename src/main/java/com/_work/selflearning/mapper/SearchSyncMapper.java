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

import com._work.selflearning.entity.SearchSyncEntity;

/**
 * 搜索同步域：searchsync。
 *
 * 题目在 MySQL 提交后投递一条同步任务，由后台任务把变更推送到 Elasticsearch。
 * 同步失败只更新本表状态，不回滚已提交的题目事务。
 */
@Mapper
public interface SearchSyncMapper {

    @Insert("""
        INSERT INTO `searchsync`(question_id, operation, status, last_error)
        VALUES(#{question_id}, #{operation}, IFNULL(#{status}, 'pending'), #{last_error})
        """)
    @Options(useGeneratedKeys = true, keyProperty = "sync_id")
    int newSearchSync(SearchSyncEntity entity);

    @Select("""
        SELECT sync_id, question_id, operation, status, attempt_count, last_error, created_at, updated_at
        FROM `searchsync`
        WHERE sync_id = #{sync_id}
        """)
    @Results(id = "searchSyncResult", value = {
        @Result(column = "sync_id", property = "sync_id"),
        @Result(column = "question_id", property = "question_id"),
        @Result(column = "operation", property = "operation"),
        @Result(column = "status", property = "status"),
        @Result(column = "attempt_count", property = "attempt_count"),
        @Result(column = "last_error", property = "last_error"),
        @Result(column = "created_at", property = "created_at"),
        @Result(column = "updated_at", property = "updated_at")
    })
    SearchSyncEntity getSearchSync(@Param("sync_id") Long sync_id);

    /** 待重试任务：pending 与 failed 都算，按投递顺序取一批。 */
    @Select("""
        SELECT sync_id, question_id, operation, status, attempt_count, last_error, created_at, updated_at
        FROM `searchsync`
        WHERE status IN ('pending', 'failed')
        ORDER BY sync_id
        LIMIT #{limit}
        """)
    @ResultMap("searchSyncResult")
    List<SearchSyncEntity> listRetryableSearchSyncs(@Param("limit") Integer limit);

    @Update("""
        UPDATE `searchsync`
        SET status = 'succeeded',
            attempt_count = attempt_count + 1,
            last_error = NULL
        WHERE sync_id = #{sync_id}
        """)
    int markSearchSyncSucceeded(@Param("sync_id") Long sync_id);

    @Update("""
        UPDATE `searchsync`
        SET status = 'failed',
            attempt_count = attempt_count + 1,
            last_error = #{last_error}
        WHERE sync_id = #{sync_id}
        """)
    int markSearchSyncFailed(@Param("sync_id") Long sync_id, @Param("last_error") String last_error);

    /** ES 文档删除成功后清理该题的同步任务。 */
    @Delete("DELETE FROM `searchsync` WHERE question_id = #{question_id}")
    int deleteSearchSyncsByQuestion(@Param("question_id") Long question_id);
}
