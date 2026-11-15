package com._work.selflearning.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;

import com._work.selflearning.entity.QuestionEntity;

@Mapper 
public interface QuestionMapper {
    @Insert("INSERT INTO `question`(userid, content) VALUES(#{userid}, #{content})")
    int newQuestion(QuestionEntity entity);

    // @Update()
    // int
}
