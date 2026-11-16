package com._work.selflearning.dto;

import java.math.BigDecimal;

/** 作答记录展示项。 */
public record AnswerRecordView(
        Long answerRecordId,
        Long questionId,
        Long reviewSheetQuestionId,
        String sourceType,
        String userAnswer,
        BigDecimal score,
        BigDecimal maxScore) {
}
