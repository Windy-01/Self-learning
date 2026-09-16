package com._work.selflearning.controller;

import org.springframework.web.bind.annotation.RestController;

import com._work.selflearning.service.ExampleService;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;



@RestController
@RequestMapping("example")
public class ExampleController {
    private final ExampleService service;

    public ExampleController(ExampleService service){
        this.service = service;
    }

    @GetMapping("path")
    public String getMethodName(@RequestParam String param) {
        return service.helloWorld();
    }
    
    @PostMapping("upload")
    public String upload() {
        return "";
    }
    
}
