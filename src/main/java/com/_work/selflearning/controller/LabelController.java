package com._work.selflearning.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController 
@RequestMapping("/api/label")
public class LabelController {
    @GetMapping("")
    public ResponseEntity<?> label(@RequestParam String param) throws Exception {
        return ResponseEntity.ok(null);
    }
    
    @GetMapping("search")
    public ResponseEntity<?> search(@RequestParam String quary) throws Exception {
        return ResponseEntity.ok(null);
    }

    @GetMapping("create")
    public ResponseEntity<?> create(@RequestParam String param) throws Exception {
        return ResponseEntity.ok(null);
    }
    
}
