package com._work.selflearning.service;

import org.springframework.stereotype.Service;

import com._work.selflearning.entity.LearningStat;
import com._work.selflearning.repositoty.QuestionRespository;

/**
 * 学情统计：目前只有总体概览。
 *
 * 另外两类统计挂在自己的业务域下，不在这里重复：
 * - 标签维度（题目数 / 已作答数 / 通过率）→ GET /api/label/statistics
 * - 知识点掌握度（得分率）→ GET /api/knowledge/statistics
 */
@Service
public class StatisticsService {
    private final QuestionRespository questionRepo;

    public StatisticsService(QuestionRespository questionRepo) {
        this.questionRepo = questionRepo;
    }

    /** 学情总览：题目总数、已解决/未解决、已作答题目数、作答次数、总体得分率。 */
    public LearningStat overview(Long userid) {
        return questionRepo.learningStatistics(userid);
    }
}
