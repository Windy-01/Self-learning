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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com._work.selflearning.dto.AnswerRecordView;
import com._work.selflearning.dto.QuestionDetail;
import com._work.selflearning.dto.QuestionRequest;
import com._work.selflearning.dto.QuestionSummary;
import com._work.selflearning.dto.SearchResponse;
import com._work.selflearning.dto.UploadedImage;
import com._work.selflearning.entity.KnowledgePointEntity;
import com._work.selflearning.entity.TagEntity;
import com._work.selflearning.service.QuestionService;

/**
 * 题目接口。学生身份不接收前端传参，统一从安全上下文取（演示阶段固定 userid = 1）。
 *
 * 路径里的 {id} 一律是题目 ID（question.question_id）。
 */
@RestController
@RequestMapping("/api/question")
public class QuestionControlller {
    private final QuestionService question;

    public QuestionControlller(QuestionService question) {
        this.question = question;
    }

    // ---------------- 搜索与上传 ----------------

    /** 关键词搜索自己的题目；keyword 为空则返回全部（分页）。 */
    @GetMapping("/search")
    public ResponseEntity<SearchResponse> search(@RequestParam(required = false) String keyword,
                                                 @RequestParam(defaultValue = "0") int page,
                                                 @RequestParam(defaultValue = "10") int size)
            throws Exception {
        return ResponseEntity.ok(question.search(getUserID(), keyword, page, size));
    }

    /** 单独上传一张图片，返回 object key 与预览 URL。 */
    @PostMapping("/img/upload")
    public ResponseEntity<UploadedImage> imgUpload(@RequestPart("img") MultipartFile img) throws Exception {
        return ResponseEntity.ok(question.uploadImage(img));
    }

    /** 上传试卷图片并创建题目；content 是题干 JSON。 */
    @PostMapping("/upload")
    public ResponseEntity<Map<String, Long>> upload(@RequestPart("file") MultipartFile file,
                                                    @RequestPart("content") String content)
            throws Exception {
        return ResponseEntity.ok(Map.of("questionId", question.upload(getUserID(), file, content)));
    }

    // ---------------- 题目 ----------------

    /** 题目列表；status 可选 unresolved / resolved。 */
    @GetMapping("/history")
    public ResponseEntity<List<QuestionSummary>> history(@RequestParam(required = false) String status)
            throws Exception {
        return ResponseEntity.ok(question.list(getUserID(), status));
    }

    @GetMapping("/{id}")
    public ResponseEntity<QuestionDetail> detail(@PathVariable Long id) throws Exception {
        return ResponseEntity.ok(question.detail(getUserID(), id));
    }

    /** 局部更新：只改请求里传了的字段；传 answer 时一并更新答案。 */
    @PutMapping("/{id}")
    public ResponseEntity<QuestionDetail> update(@PathVariable Long id,
                                                 @RequestBody QuestionRequest request) throws Exception {
        return ResponseEntity.ok(question.update(getUserID(), id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, Boolean>> delete(@PathVariable Long id) throws Exception {
        return ResponseEntity.ok(Map.of("deleted", question.delete(getUserID(), id)));
    }

    // ---------------- 标签 ----------------

    @GetMapping("/{id}/labels")
    public ResponseEntity<List<TagEntity>> labels(@PathVariable Long id) throws Exception {
        return ResponseEntity.ok(question.listTags(getUserID(), id));
    }

    @PutMapping("/{id}/label/add")
    public ResponseEntity<Map<String, Boolean>> addLabel(@PathVariable Long id,
                                                         @RequestParam Long tagId) throws Exception {
        return ResponseEntity.ok(Map.of("added", question.addTag(getUserID(), id, tagId)));
    }

    @DeleteMapping("/{id}/label/del")
    public ResponseEntity<Map<String, Boolean>> delLabel(@PathVariable Long id,
                                                         @RequestParam Long tagId) throws Exception {
        return ResponseEntity.ok(Map.of("removed", question.removeTag(getUserID(), id, tagId)));
    }

    // ---------------- 知识点 ----------------

    @GetMapping("/{id}/knowledges")
    public ResponseEntity<List<KnowledgePointEntity>> knowledges(@PathVariable Long id) throws Exception {
        return ResponseEntity.ok(question.listKnowledgePoints(getUserID(), id));
    }

    @PutMapping("/{id}/knowledge/add")
    public ResponseEntity<Map<String, Boolean>> addKnowledge(@PathVariable Long id,
                                                             @RequestParam Long knowledgePointId)
            throws Exception {
        return ResponseEntity.ok(Map.of("added", question.addKnowledgePoint(getUserID(), id, knowledgePointId)));
    }

    @DeleteMapping("/{id}/knowledge/del")
    public ResponseEntity<Map<String, Boolean>> delKnowledge(@PathVariable Long id,
                                                             @RequestParam Long knowledgePointId)
            throws Exception {
        return ResponseEntity.ok(Map.of("removed",
                question.removeKnowledgePoint(getUserID(), id, knowledgePointId)));
    }

    // ---------------- 作答历史 ----------------

    @GetMapping("/{id}/history")
    public ResponseEntity<List<AnswerRecordView>> questionHistory(@PathVariable Long id) throws Exception {
        return ResponseEntity.ok(question.listAnswerRecords(getUserID(), id));
    }

    private Long getUserID() {
        Object principal = SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        return principal instanceof Long userid ? userid : Long.valueOf(principal.toString());
    }
}
