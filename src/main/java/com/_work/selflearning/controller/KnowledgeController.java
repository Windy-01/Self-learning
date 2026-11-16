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

import com._work.selflearning.entity.KnowledgePointEntity;
import com._work.selflearning.entity.KnowledgeStat;
import com._work.selflearning.service.KnowledgeService;

/**
 * 知识点接口。与标签独立：知识点用于学情统计与抽题，
 * 读取包含系统预置知识点（userid = 0），写操作只对自己创建的生效。
 */
@RestController
@RequestMapping("/api/knowledge")
public class KnowledgeController {
    private final KnowledgeService knowledge;

    public KnowledgeController(KnowledgeService knowledge) {
        this.knowledge = knowledge;
    }

    /** 自己的 + 系统预置。 */
    @GetMapping("")
    public ResponseEntity<List<KnowledgePointEntity>> knowledge() {
        return ResponseEntity.ok(knowledge.list(getUserID()));
    }

    /** 只取自己创建的。 */
    @GetMapping("/mine")
    public ResponseEntity<List<KnowledgePointEntity>> mine() {
        return ResponseEntity.ok(knowledge.listMine(getUserID()));
    }

    /** 掌握度：按得分率升序，没做过的 scoreRate 为 null 排在最后。 */
    @GetMapping("/statistics")
    public ResponseEntity<List<KnowledgeStat>> statistics() {
        return ResponseEntity.ok(knowledge.statistics(getUserID()));
    }

    @GetMapping("/search")
    public ResponseEntity<List<KnowledgePointEntity>> search(@RequestParam(required = false) String keyword) {
        return ResponseEntity.ok(knowledge.search(getUserID(), keyword));
    }

    /** 创建知识点；同名已存在时直接返回已有的。 */
    @PostMapping("/create")
    public ResponseEntity<KnowledgePointEntity> create(@RequestParam String name) {
        return ResponseEntity.ok(knowledge.create(getUserID(), name));
    }

    @PutMapping("/{id}/rename")
    public ResponseEntity<Map<String, Boolean>> rename(@PathVariable Long id,
                                                       @RequestParam String name) {
        return ResponseEntity.ok(Map.of("renamed", knowledge.rename(getUserID(), id, name)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, Boolean>> delete(@PathVariable Long id) {
        return ResponseEntity.ok(Map.of("deleted", knowledge.delete(getUserID(), id)));
    }

    private Long getUserID() {
        Object principal = SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        return principal instanceof Long userid ? userid : Long.valueOf(principal.toString());
    }
}
