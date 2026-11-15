package com._work.selflearning.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class QuestionStatEntity {
    public Long userid;
    public Long question_id;
    public Integer attempt_count;
    public BigDecimal total_score;
    public BigDecimal total_max_score;
    public BigDecimal score_rate;
    public LocalDateTime updated_at;
}
