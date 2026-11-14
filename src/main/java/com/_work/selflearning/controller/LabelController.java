package com._work.selflearning.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.PostMapping;

import com._work.selflearning.service.LabelService;

@RestController 
@RequestMapping("/api/label")
public class LabelController { 
    private final LabelService label;

    public LabelController(LabelService label) {
        this.label = label;
    }

    @GetMapping("")
    public ResponseEntity<?> label() throws Exception {
        return ResponseEntity.ok(null);
    }
    
    @GetMapping("/search")
    public ResponseEntity<?> search(@RequestParam String quary) throws Exception {
        return ResponseEntity.ok(null);
    }

    @PostMapping("/create")
    public ResponseEntity<?> create(@RequestParam String param) throws Exception {
        return ResponseEntity.ok(null);
    }
    
}
