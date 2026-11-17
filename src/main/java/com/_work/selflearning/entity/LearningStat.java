package com._work.selflearning.entity;

import java.math.BigDecimal;

/**
 * 学情总览，不是表实体。
 * 由 question 与 questionstat 聚合而来，对应使用流程「获取学习情况」。
 *
 * 只统计当前学生的数据；题目数为 0 时各项计数为 0、score_rate 为 null。
 */
public class LearningStat {
    /** 题目总数 */
    public Integer total_questions;
    /** 已解决题目数（status = resolved） */
    public Integer resolved_count;
    /** 未解决题目数（status = unresolved） */
    public Integer unresolved_count;
    /** 至少完成过一次已评分作答的题目数 */
    public Integer attempted_questions;
    /** 已评分作答次数合计 */
    public Integer attempt_count;
    public BigDecimal total_score;
    public BigDecimal total_max_score;
    /** 总体得分率 = total_score / total_max_score；没有已评分作答时为 null */
    public BigDecimal score_rate;
}
