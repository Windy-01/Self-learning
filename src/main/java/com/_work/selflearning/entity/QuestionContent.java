package com._work.selflearning.entity;

import java.util.List;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@AllArgsConstructor @NoArgsConstructor @Getter @Setter 
public class QuestionContent {
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private Long question_id;
    private Long userid;
    private String type;
    private String choice_mode;
    private String stem_markup;
    private List<Option> options;
    
    public QuestionContent(String content) {
        try {
            QuestionContent value = OBJECT_MAPPER.readValue(content, QuestionContent.class);
            this.question_id = value.question_id;
            this.userid = value.userid;
            this.type = value.type;
            this.choice_mode = value.choice_mode;
            this.stem_markup = value.stem_markup;
            this.options = value.options;
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException("Invalid question content JSON", exception);
        }
    }

    @AllArgsConstructor @NoArgsConstructor @Getter @Setter
    public static class Option {
        private String key;
        private String markup;
    }

    @Override 
    public String toString() {
        try {
            return OBJECT_MAPPER.writeValueAsString(this);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Unable to serialize question content", exception);
        }
    }
}
