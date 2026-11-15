package com._work.selflearning.entity;

import java.time.LocalDateTime;

public class ReviewSheetQuestionEntity {
    public Long review_sheet_question_id;
    public Long review_sheet_id;
    public Long question_id;
    public Integer seq_no;
    public String content_snapshot;
    public String image_keys_snapshot;
    public String answer_snapshot;
    public LocalDateTime created_at;
}
