package com._work.selflearning.controller;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com._work.selflearning.service.KnowledgeService;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PostMapping;


@RestController 
@RequestMapping("/api/knowledge")
public class KnowledgeController { 
    private final KnowledgeService knowledge;

    public KnowledgeController(KnowledgeService knowledge) {
        this.knowledge = knowledge;
    }

    @GetMapping("")
    public ResponseEntity<?> knowledge() throws Exception {
        return ResponseEntity.ok(null);
    }

    @GetMapping("/mine")
    public ResponseEntity<?> mine() throws Exception {
        return ResponseEntity.ok(null);
    }

    @GetMapping("/statistics")
    public ResponseEntity<?> statistics() throws Exception {
        return ResponseEntity.ok(null);
    }
    
    @GetMapping("/search")
    public ResponseEntity<?> search(@RequestParam String quary) throws Exception {
        return ResponseEntity.ok(null);
    }

    @PostMapping("/create")
    public ResponseEntity<?> create(@RequestParam String quary) throws Exception {
        return ResponseEntity.ok(null);
    }

    private Long getUserID(){
        return Long.valueOf(SecurityContextHolder.getContext().getAuthentication().getPrincipal().toString());
    }
}
