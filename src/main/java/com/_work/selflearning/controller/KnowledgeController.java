package com._work.selflearning.controller;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;


@RestController 
@RequestMapping("/api/knowledge")
public class KnowledgeController {
    @GetMapping("")
    public ResponseEntity<?> knowledge(@RequestParam String param) throws Exception {
        return ResponseEntity.ok(null);
    }

    @GetMapping("statistics")
    public ResponseEntity<?> statistics(@RequestParam String statistics) throws Exception {
        return ResponseEntity.ok(null);
    }
    
    @GetMapping("search")
    public ResponseEntity<?> search(@RequestParam String quary) throws Exception {
        return ResponseEntity.ok(null);
    }

    @GetMapping("create")
    public ResponseEntity<?> create(@RequestParam String quary) throws Exception {
        return ResponseEntity.ok(null);
    }

}
