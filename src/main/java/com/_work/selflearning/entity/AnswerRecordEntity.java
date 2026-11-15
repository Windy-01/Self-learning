package com._work.selflearning.entity;

import java.math.BigDecimal;

public class AnswerRecordEntity {
    public Long answer_record_id;
    public Long userid;
    public Long question_id;
    public String source_type;
    public Long review_sheet_question_id;
    public String user_answer;
    public BigDecimal score;
    public BigDecimal max_score;
}
