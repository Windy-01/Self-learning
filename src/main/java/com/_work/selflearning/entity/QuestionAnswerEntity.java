package com._work.selflearning.entity;

import java.time.LocalDateTime;

public class QuestionAnswerEntity {
    public Long question_id;
    public String content;
    public String image_keys;
    public Integer version;
    public LocalDateTime created_at;
    public LocalDateTime updated_at;
}
