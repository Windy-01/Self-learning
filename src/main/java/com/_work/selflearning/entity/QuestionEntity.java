package com._work.selflearning.entity;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@AllArgsConstructor @NoArgsConstructor @Getter @Setter  
public class QuestionEntity {
    public Long question_id;
    public Long userid;
    public Long source_batch_id;
    public String content;
    public String image_keys;
    public String status;
    public String source;
    public LocalDateTime created_at;
    public LocalDateTime updated_at;
}
