package com._work.selflearning.entity;

/**
 * 标签下的题目数量统计，不是表实体。
 * 由 questiontag 关联 question 聚合而来，供管理端「统计各个标签下的题目数量」使用。
 */
public class LabelStat {
    public Long tag_id;
    public String name;
    public Integer question_count;
}
