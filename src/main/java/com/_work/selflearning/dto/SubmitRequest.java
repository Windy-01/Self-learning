package com._work.selflearning.dto;

import java.math.BigDecimal;
import java.util.List;

import lombok.Data;

/**
 * 提交复习卷的请求体。
 *
 * 得分由调用方给出（前端自评或自动判分的结果），服务端只做范围校验并落库；
 * 答案快照留在服务端，不随这个请求往返。
 */
@Data
public class SubmitRequest {
    private List<Answer> answers;

    @Data
    public static class Answer {
        /** 卷内题目实例 ID，必填 */
        private Long reviewSheetQuestionId;
        /** 原始题目 ID，必填 */
        private Long questionId;
        private String userAnswer;
        /** 与 maxScore 同时为 null 表示这题未评分 */
        private BigDecimal score;
        private BigDecimal maxScore;
    }
}
