package com._work.selflearning.dto;

import java.time.LocalDateTime;
import java.util.List;

/** 题目列表项：只带展示需要的字段，不返回答案。 */
public record QuestionSummary(
        Long questionId,
        String type,
        String choiceMode,
        String stemMarkup,
        String status,
        String source,
        List<String> imageUrls,
        LocalDateTime createdAt) {
}
