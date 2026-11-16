package com._work.selflearning.dto;

import java.util.List;

import com._work.selflearning.entity.QuestionContent;
import com._work.selflearning.entity.ReviewSheetEntity;

/** 复习卷详情：卷头 + 卷内题目（按 seq_no），不含答案快照。 */
public record ReviewSheetDetail(ReviewSheetEntity sheet, List<Item> items) {

    public record Item(
            Long reviewSheetQuestionId,
            Integer seqNo,
            Long questionId,
            QuestionContent content,
            List<String> imageUrls) {
    }
}
