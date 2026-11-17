package com._work.selflearning.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com._work.selflearning.entity.LearningStat;
import com._work.selflearning.service.StatisticsService;

/**
 * 学情统计接口。
 *
 * 这里只放跨业务域的汇总；标签、知识点的统计仍挂在各自路径下：
 * /api/label/statistics、/api/knowledge/statistics。
 */
@RestController
@RequestMapping("/api/statistics")
public class StatisticsController {
    private final StatisticsService statistics;

    public StatisticsController(StatisticsService statistics) {
        this.statistics = statistics;
    }

    /** 学情总览，供「学习情况」页顶部卡片使用。 */
    @GetMapping("/overview")
    public ResponseEntity<LearningStat> overview() {
        return ResponseEntity.ok(statistics.overview(getUserID()));
    }

    private Long getUserID() {
        Object principal = SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        return principal instanceof Long userid ? userid : Long.valueOf(principal.toString());
    }
}
