package com._work.selflearning.controller;

import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;


@RestController 
@RequestMapping("/api/question")
public class QuestionControlller {
    @PostMapping("/upload")
    public ResponseEntity<?> upload(@RequestPart("file") MultipartFile file) throws Exception {
        return null;
    }
    
    @GetMapping("/{id}")
    public ResponseEntity<?> detail(@PathVariable String id) throws Exception {
        return null;
    }
    
    @GetMapping("path")
    public String getMethodName(@RequestParam String param) throws Exception {
        return new String();
    }
    
}
