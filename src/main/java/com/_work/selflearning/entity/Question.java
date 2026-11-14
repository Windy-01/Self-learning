package com._work.selflearning.entity;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@AllArgsConstructor @NoArgsConstructor @Getter @Setter 
public class Question {
    private String question_id;
    private Long userid;
    private String type;
    private String choice_mode;
    private String stem_markup;
    private List<option> options;
   
    @AllArgsConstructor @NoArgsConstructor @Getter @Setter
    public static class option {
        private String key;
        private String markup;
    }
}
