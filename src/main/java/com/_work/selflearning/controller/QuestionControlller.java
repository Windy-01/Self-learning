package com._work.selflearning.controller;

import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;


@RestController 
@RequestMapping("/api/question")
public class QuestionControlller {
    @GetMapping("/search")
    public ResponseEntity<?> search(@RequestParam String quary){
        return ResponseEntity.ok(null);
    }

    @PostMapping("/upload")
    public ResponseEntity<?> upload(@RequestPart("file") MultipartFile file) throws Exception {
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
    public ResponseEntity<?> labels(@RequestParam String param) throws Exception {
        return ResponseEntity.ok(null);
    }

    @PutMapping("/{id}/label/add")
    public ResponseEntity<?> addLabel(@RequestParam String param) throws Exception {
        return ResponseEntity.ok(null);
    }
    
    @DeleteMapping("/{id}/label/del")
    public ResponseEntity<?> delLabel(@RequestParam String param) throws Exception {
        return ResponseEntity.ok(null);
    }
    
    @GetMapping("/{id}/knowledges")
    public ResponseEntity<?> knowledges(@RequestParam String param) throws Exception {
        return ResponseEntity.ok(null);
    }

    @PutMapping("/{id}/knowledge/add")
    public ResponseEntity<?> addKnowledge(@RequestParam String param) throws Exception {
        return ResponseEntity.ok(null);
    }
    
    @DeleteMapping("/{id}/knowledge/del")
    public ResponseEntity<?> delKnowledge(@RequestParam String param) throws Exception {
        return ResponseEntity.ok(null);
    }

    @GetMapping("/{id}/history")
    public ResponseEntity<?> history(@RequestParam String param) throws Exception {
        return ResponseEntity.ok(null);
    }
    
}
