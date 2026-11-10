package com._work.selflearning.repositoty;

import org.springframework.stereotype.Repository;

import io.minio.MinioClient;

@Repository 
public class MinioRepo {
    private final MinioClient minio;
    
    public MinioRepo(MinioClient minio){
        this.minio = minio;
    }
}
