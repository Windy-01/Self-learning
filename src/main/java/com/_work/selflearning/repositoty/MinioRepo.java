package com._work.selflearning.repositoty;

import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

import org.springframework.stereotype.Repository;

import com._work.selflearning.configuration.MinIOConfig;

import io.minio.GetPresignedObjectUrlArgs;
import io.minio.MinioClient;
import io.minio.UploadObjectArgs;
import io.minio.http.Method;

@Repository 
public class MinioRepo {
    private final MinioClient minio;
    private final MinIOConfig cfg;
    
    public MinioRepo(MinioClient minio, MinIOConfig cfg) {
        this.minio = minio;
        this.cfg = cfg;
    }

    public void saveQuestion(String savePath, Path filePath) throws Exception {
        save(savePath, filePath);
    }

    public String getPresignedUrl(String filePath) throws Exception {
        return minio.getPresignedObjectUrl(GetPresignedObjectUrlArgs.builder()
            .method(Method.GET).bucket(cfg.getBucket()).object(filePath)
            .expiry(30, TimeUnit.MINUTES).build());
    }

    private void save(String savePath, Path filePath) throws Exception {
        minio.uploadObject(
            UploadObjectArgs.builder()
                .bucket(cfg.getBucket())
                .object(savePath)
                .filename(filePath.toAbsolutePath().toString())
                .build());
    }

}
