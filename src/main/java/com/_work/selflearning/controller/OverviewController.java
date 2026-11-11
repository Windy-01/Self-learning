package com._work.selflearning.controller;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;


@RestController 
@RequestMapping("/api/overview")
public class OverviewController {
    @GetMapping("/generate")
    public ResponseEntity<?> generate(@RequestParam String number, @RequestParam String label) throws Exception {
        return ResponseEntity.ok(null);
    }
    
    @GetMapping("/{id}")
    public ResponseEntity<?> detail(@RequestParam String param) throws Exception {
        return ResponseEntity.ok(null);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> delete() throws Exception {
        return ResponseEntity.ok(null);
    }

    @GetMapping("/history")
    public ResponseEntity<?> history(@RequestParam String param) {
        return ResponseEntity.ok(null);
    }
    
}
