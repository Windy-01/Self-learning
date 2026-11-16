package com._work.selflearning.dto;

import java.util.List;

import lombok.Data;

/**
 * 新建 / 更新题目的请求体。
 * 更新时字段为 null 表示「不修改」，所以无法通过这个接口把 source、答案清空。
 */
@Data
public class QuestionRequest {
    /** 题干 JSON，结构见 QuestionContent */
    private String content;
    /** 来源文本，如教材、试卷名 */
    private String source;
    /** unresolved / resolved */
    private String status;
    /** 题干图片的 MinIO object key */
    private List<String> imageKeys;
    /** 答案或解析内容，null 表示不修改答案 */
    private String answer;
    /** 答案图片的 object key */
    private List<String> answerImageKeys;
}
