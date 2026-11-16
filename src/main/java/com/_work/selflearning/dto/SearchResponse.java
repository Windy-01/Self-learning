package com._work.selflearning.dto;

import java.util.List;

/** 搜索结果：命中总数 + 当前页。ES 里没有图片信息，需要图片请再取详情。 */
public record SearchResponse(long total, int page, int size, List<Hit> items) {

    public record Hit(Long questionId, String type, String choiceMode, String stemMarkup) {
    }
}
