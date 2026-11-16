package com._work.selflearning.mapper;

import java.util.List;

import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com._work.selflearning.SelflearningApplication;
import com._work.selflearning.entity.QuestionContent;
import com._work.selflearning.entity.QuestionEntity;

@SpringBootTest (classes = SelflearningApplication.class)
@TestMethodOrder (MethodOrderer.OrderAnnotation.class)
public class Question {
    @Autowired
    private QuestionMapper mapper;

    @Test 
    void insert() {
        QuestionContent content = new QuestionContent(1L, 1L, "choice", "", "Test Context Origin", List.of(new QuestionContent.Option("A.","A word"), new QuestionContent.Option("B.", "Blank")));

        QuestionEntity question = new QuestionEntity();
        question.setUserid(1L);
        question.setContent(content.toString());
        mapper.newQuestion(question);

        System.out.println("content:"+content.toString());
    }
    
    @Test 
    void update() {
        mapper.updateQuestionStatus(1L,6L,"resolved");
    }
}
