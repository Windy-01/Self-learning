package com._work.selflearning.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class ReviewSheetEntity {
    public Long review_sheet_id;
    public Long userid;
    public String title;
    public Integer status;
    public Integer question_count;
    public BigDecimal total_score;
    public BigDecimal total_max_score;
    public BigDecimal score_rate;
    public LocalDateTime created_at;
    public LocalDateTime submitted_at;
    public LocalDateTime updated_at;
}
