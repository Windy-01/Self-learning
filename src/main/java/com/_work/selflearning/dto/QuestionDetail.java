package com._work.selflearning.dto;

import java.time.LocalDateTime;
import java.util.List;

import com._work.selflearning.entity.KnowledgePointEntity;
import com._work.selflearning.entity.QuestionContent;
import com._work.selflearning.entity.QuestionStatEntity;
import com._work.selflearning.entity.TagEntity;

/** 题目详情：题干、图片 URL、答案、标签、知识点、该学生的统计。 */
public record QuestionDetail(
        Long questionId,
        QuestionContent content,
        List<String> imageUrls,
        String answer,
        List<String> answerImageUrls,
        String status,
        String source,
        LocalDateTime createdAt,
        List<TagEntity> tags,
        List<KnowledgePointEntity> knowledgePoints,
        QuestionStatEntity stat) {
}
