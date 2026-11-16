package com._work.selflearning.controller;

import java.util.List;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com._work.selflearning.entity.LabelStat;
import com._work.selflearning.entity.TagEntity;
import com._work.selflearning.service.LabelService;

/**
 * 标签接口。标签是学生私有数据，读取会带上系统预置标签（userid = 0），
 * 改名 / 删除 / 合并只对自己创建的标签生效。
 */
@RestController
@RequestMapping("/api/label")
public class LabelController {
    private final LabelService label;

    public LabelController(LabelService label) {
        this.label = label;
    }

    /** 自己的标签 + 系统标签。 */
    @GetMapping("")
    public ResponseEntity<List<TagEntity>> label() {
        return ResponseEntity.ok(label.list(getUserID()));
    }

    /** 名称模糊搜索；keyword 为空等同于全量列表。 */
    @GetMapping("/search")
    public ResponseEntity<List<TagEntity>> search(@RequestParam(required = false) String keyword) {
        return ResponseEntity.ok(label.search(getUserID(), keyword));
    }

    /** 创建标签；同名已存在时直接返回已有的。 */
    @PostMapping("/create")
    public ResponseEntity<TagEntity> create(@RequestParam String name) {
        return ResponseEntity.ok(label.create(getUserID(), name));
    }

    @PutMapping("/{id}/rename")
    public ResponseEntity<Map<String, Boolean>> rename(@PathVariable Long id,
                                                       @RequestParam String name) {
        return ResponseEntity.ok(Map.of("renamed", label.rename(getUserID(), id, name)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, Boolean>> delete(@PathVariable Long id) {
        return ResponseEntity.ok(Map.of("deleted", label.delete(getUserID(), id)));
    }

    /** 合并标签：from 下的题目并入 to，然后删掉 from。 */
    @PostMapping("/merge")
    public ResponseEntity<Map<String, Boolean>> merge(@RequestParam Long fromTagId,
                                                      @RequestParam Long toTagId) {
        return ResponseEntity.ok(Map.of("merged", label.merge(getUserID(), fromTagId, toTagId)));
    }

    /** 每个标签下的题目数量，按题目数倒序。 */
    @GetMapping("/statistics")
    public ResponseEntity<List<LabelStat>> statistics() {
        return ResponseEntity.ok(label.statistics(getUserID()));
    }

    private Long getUserID() {
        Object principal = SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        return principal instanceof Long userid ? userid : Long.valueOf(principal.toString());
    }
}
