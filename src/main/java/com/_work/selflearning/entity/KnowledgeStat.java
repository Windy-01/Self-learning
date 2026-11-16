package com._work.selflearning.entity;

import java.math.BigDecimal;

/**
 * 知识点掌握度聚合结果，不是表实体。
 * 由 questionknowledgepoint 关联 question 与 questionstat 聚合而来。
 */
public class KnowledgeStat {
    public Long knowledge_point_id;
    public String name;
    /** 该知识点下当前学生的题目数 */
    public Integer question_count;
    /** 已评分作答次数合计 */
    public Integer attempt_count;
    public BigDecimal total_score;
    public BigDecimal total_max_score;
    /** total_score / total_max_score；没有有效作答时为 null */
    public BigDecimal score_rate;
}
