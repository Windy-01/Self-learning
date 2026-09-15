package com._work.selflearning.service;

import org.springframework.stereotype.Service;

import io.minio.MinioClient;

@Service 
public class ExampleService {
    private final MinioClient minio;

    public ExampleService(MinioClient minio){
        this.minio = minio;
    }

    public String helloWorld(){
        return "Hello World!";
    }
}
