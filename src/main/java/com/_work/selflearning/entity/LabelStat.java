package com._work.selflearning.entity;

import java.math.BigDecimal;

/**
 * 标签下的题目统计，不是表实体。
 * 由 questiontag 关联 question 与 questionstat 聚合而来，
 * 对应需求「统计各个标签下的题目数量」与使用流程「对单个标签内的题目统计通过率和题目数量」。
 */
public class LabelStat {
    public Long tag_id;
    public String name;
    /** 该标签下当前学生的题目数 */
    public Integer question_count;
    /** 其中至少完成过一次已评分作答的题目数；为 0 表示这批题都还没做过 */
    public Integer attempted_count;
    /** 通过率 = 累计得分 / 累计满分；没有任何已评分作答时为 null */
    public BigDecimal score_rate;
}
