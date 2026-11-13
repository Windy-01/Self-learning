package com._work.selflearning.controller;

import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com._work.selflearning.service.QuestionService;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;


@RestController 
@RequestMapping("/api/question")
public class QuestionControlller {
    private final QuestionService question;

    public QuestionControlller(QuestionService question) {
        this.question = question;
    }

    @GetMapping("/search")
    public ResponseEntity<?> search(@RequestParam String quary){
        return ResponseEntity.ok(null);
    }

    @PostMapping("/img/upload")
    public ResponseEntity<?> imgUpload(@RequestPart("img") MultipartFile img) throws Exception {
        return ResponseEntity.ok(null);
    }

    @PostMapping("/upload")
    public ResponseEntity<?> upload(@RequestPart("file") MultipartFile file,
                                    @RequestBody String Context) throws Exception {
        return ResponseEntity.ok(null);
    }

    @GetMapping("/history")
    public ResponseEntity<?> history() throws Exception {
        return ResponseEntity.ok(null);
    }
    
    
    @GetMapping("/{id}")
    public ResponseEntity<?> detail(@PathVariable String id) throws Exception {
        return ResponseEntity.ok(null);
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> updata(@PathVariable String id) throws Exception {
        return ResponseEntity.ok(null);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> delete(@PathVariable String id) throws Exception {
        return ResponseEntity.ok(null);
    }

    @GetMapping("/{id}/labels")
    public ResponseEntity<?> labels(@PathVariable String id) throws Exception {
        return ResponseEntity.ok(null);
    }

    @PutMapping("/{id}/label/add")
    public ResponseEntity<?> addLabel(@PathVariable String id) throws Exception {
        return ResponseEntity.ok(null);
    }
    
    @DeleteMapping("/{id}/label/del")
    public ResponseEntity<?> delLabel(@PathVariable String id) throws Exception {
        return ResponseEntity.ok(null);
    }
    
    @GetMapping("/{id}/knowledges")
    public ResponseEntity<?> knowledges(@PathVariable String id) throws Exception {
        return ResponseEntity.ok(null);
    }

    @PutMapping("/{id}/knowledge/add")
    public ResponseEntity<?> addKnowledge(@PathVariable String id) throws Exception {
        return ResponseEntity.ok(null);
    }
    
    @DeleteMapping("/{id}/knowledge/del")
    public ResponseEntity<?> delKnowledge(@PathVariable String id) throws Exception {
        return ResponseEntity.ok(null);
    }

    @GetMapping("/{id}/history")
    public ResponseEntity<?> questionHistory(@PathVariable String id) throws Exception {
        return ResponseEntity.ok(null);
    }
    
}
