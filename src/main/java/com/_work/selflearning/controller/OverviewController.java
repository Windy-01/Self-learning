package com._work.selflearning.controller;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com._work.selflearning.service.OverviewService;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PostMapping;



@RestController 
@RequestMapping("/api/overview")
public class OverviewController {
    private final OverviewService overview;

    public OverviewController(OverviewService overview) {
        this.overview = overview;
    }

    @PostMapping("/generate")
    public ResponseEntity<?> generate(@RequestParam(required=false) String number, 
                                      @RequestParam(required=false) String label) throws Exception {
        return ResponseEntity.ok(null);
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> detail(@PathVariable String id) throws Exception {
        return ResponseEntity.ok(null);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> delete(@PathVariable String id) throws Exception {
        return ResponseEntity.ok(null);
    }

    @PostMapping("/{id}/submit")
    public ResponseEntity<?> submit(@PathVariable String id) throws Exception {
        return ResponseEntity.ok(null);
    }
    

    @GetMapping("/history")
    public ResponseEntity<?> history() throws Exception {
        return ResponseEntity.ok(null);
    }
    
}
