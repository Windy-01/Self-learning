package com._work.selflearning.controller;

import java.util.List;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com._work.selflearning.dto.ReviewSheetDetail;
import com._work.selflearning.dto.SubmitRequest;
import com._work.selflearning.entity.ReviewSheetEntity;
import com._work.selflearning.service.OverviewService;

/**
 * 复习卷接口。路径里的 {id} 是复习卷 ID（reviewsheet.review_sheet_id）。
 *
 * 状态：0=已生成待作答 1=作答中 2=已提交 3=已作废。
 */
@RestController
@RequestMapping("/api/overview")
public class OverviewController {
    private final OverviewService overview;

    public OverviewController(OverviewService overview) {
        this.overview = overview;
    }

    /**
     * 生成复习卷。
     *
     * @param number           抽题数量，默认 10
     * @param tagId            按标签筛选
     * @param knowledgePointId 按知识点筛选
     * @param title            卷标题
     */
    @PostMapping("/generate")
    public ResponseEntity<ReviewSheetDetail> generate(@RequestParam(required = false) Integer number,
                                                      @RequestParam(required = false) Long tagId,
                                                      @RequestParam(required = false) Long knowledgePointId,
                                                      @RequestParam(required = false) String title)
            throws Exception {
        return ResponseEntity.ok(overview.generate(getUserID(), number, tagId, knowledgePointId, title));
    }

    /** 复习卷详情，含卷内题目与图片 URL，不含答案。 */
    @GetMapping("/{id}")
    public ResponseEntity<ReviewSheetDetail> detail(@PathVariable Long id) throws Exception {
        return ResponseEntity.ok(overview.detail(getUserID(), id));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, Boolean>> delete(@PathVariable Long id) {
        return ResponseEntity.ok(Map.of("deleted", overview.delete(getUserID(), id)));
    }

    /** 提交：带每题的作答与得分，服务端落库并回填卷总分。 */
    @PostMapping("/{id}/submit")
    public ResponseEntity<ReviewSheetEntity> submit(@PathVariable Long id,
                                                    @RequestBody SubmitRequest request) {
        return ResponseEntity.ok(overview.submit(getUserID(), id, request));
    }

    /** 作废复习卷（状态置 3）。 */
    @PostMapping("/{id}/cancel")
    public ResponseEntity<Map<String, Boolean>> cancel(@PathVariable Long id) {
        return ResponseEntity.ok(Map.of("cancelled", overview.cancel(getUserID(), id)));
    }

    /** 历史列表；status 可选。 */
    @GetMapping("/history")
    public ResponseEntity<List<ReviewSheetEntity>> history(@RequestParam(required = false) Integer status) {
        return ResponseEntity.ok(overview.history(getUserID(), status));
    }

    private Long getUserID() {
        Object principal = SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        return principal instanceof Long userid ? userid : Long.valueOf(principal.toString());
    }
}
