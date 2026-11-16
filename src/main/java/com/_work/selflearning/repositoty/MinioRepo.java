package com._work.selflearning.repositoty;

import java.io.InputStream;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import org.springframework.stereotype.Repository;

import com._work.selflearning.configuration.MinIOConfig;

import io.minio.BucketExistsArgs;
import io.minio.GetPresignedObjectUrlArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import io.minio.StatObjectArgs;
import io.minio.UploadObjectArgs;
import io.minio.errors.ErrorResponseException;
import io.minio.http.Method;
import lombok.extern.slf4j.Slf4j;

/**
 * 对象存储（MinIO）：题目图片、答案图片、批次原始试卷图片。
 *
 * 约定：
 * 1. 数据库只存 object key（如 {@code q/2026/11/<uuid>.jpg}），不存 URL；
 * 2. 读取统一走预签名 URL，有效期 30 分钟，不对外暴露 bucket；
 * 3. key 由本类生成，前缀区分用途：q=题目图、a=答案图、b=批次原图。
 */
@Slf4j
@Repository
public class MinioRepo {
    /** 题目题干图片前缀 */
    public static final String PREFIX_QUESTION = "q";
    /** 答案/解析图片前缀 */
    public static final String PREFIX_ANSWER = "a";
    /** 上传批次的原始试卷图片前缀 */
    public static final String PREFIX_BATCH = "b";

    private static final int EXPIRY_MINUTES = 30;
    private static final long UNKNOWN_SIZE_PART = 10L * 1024 * 1024;
    private static final DateTimeFormatter MONTH_PATH = DateTimeFormatter.ofPattern("yyyy/MM");

    private final MinioClient minio;
    private final MinIOConfig cfg;

    public MinioRepo(MinioClient minio, MinIOConfig cfg) {
        this.minio = minio;
        this.cfg = cfg;
    }

    // ---------------- bucket ----------------

    /** 启动或首次写入前调用；bucket 已存在时什么也不做。 */
    public void ensureBucket() throws Exception {
        if (minio.bucketExists(BucketExistsArgs.builder().bucket(cfg.getBucket()).build())) {
            return;
        }
        minio.makeBucket(MakeBucketArgs.builder().bucket(cfg.getBucket()).build());
        log.info("已创建 MinIO bucket: {}", cfg.getBucket());
    }

    // ---------------- 写入 ----------------

    /** 上传题干图片，返回写入数据库的 object key。 */
    public String saveQuestionImage(InputStream in, long size, String contentType, String originalFilename)
            throws Exception {
        return upload(buildKey(PREFIX_QUESTION, originalFilename), in, size, contentType);
    }

    /** 上传答案/解析图片，返回 object key。 */
    public String saveAnswerImage(InputStream in, long size, String contentType, String originalFilename)
            throws Exception {
        return upload(buildKey(PREFIX_ANSWER, originalFilename), in, size, contentType);
    }

    /** 上传批次的原始试卷图片，返回 object key。 */
    public String saveBatchImage(InputStream in, long size, String contentType, String originalFilename)
            throws Exception {
        return upload(buildKey(PREFIX_BATCH, originalFilename), in, size, contentType);
    }

    /** 按调用方指定的 key 上传本地文件，返回该 key。 */
    public String save(String key, Path filePath) throws Exception {
        minio.uploadObject(UploadObjectArgs.builder()
                .bucket(cfg.getBucket())
                .object(key)
                .filename(filePath.toAbsolutePath().toString())
                .build());
        return key;
    }

    /** 兼容原有入口：按指定 key 上传本地文件。 */
    public void saveQuestion(String savePath, Path filePath) throws Exception {
        save(savePath, filePath);
    }

    // ---------------- 读取 ----------------

    /** 单个 key 的预签名 GET URL；key 为空时返回 null，便于调用方直接跳过。 */
    public String getPresignedUrl(String filePath) throws Exception {
        if (filePath == null || filePath.isBlank()) {
            return null;
        }
        return minio.getPresignedObjectUrl(GetPresignedObjectUrlArgs.builder()
                .method(Method.GET).bucket(cfg.getBucket()).object(filePath)
                .expiry(EXPIRY_MINUTES, TimeUnit.MINUTES).build());
    }

    /** 批量换预签名 URL，保持入参顺序，空 key 跳过。 */
    public List<String> getPresignedUrls(Collection<String> keys) throws Exception {
        List<String> urls = new ArrayList<>();
        if (keys == null) {
            return urls;
        }
        for (String key : keys) {
            String url = getPresignedUrl(key);
            if (url != null) {
                urls.add(url);
            }
        }
        return urls;
    }

    /** 对象是否真实存在，用于校验数据库里记录的 key 是否还有效。 */
    public boolean exists(String key) throws Exception {
        if (key == null || key.isBlank()) {
            return false;
        }
        try {
            minio.statObject(StatObjectArgs.builder().bucket(cfg.getBucket()).object(key).build());
            return true;
        } catch (ErrorResponseException e) {
            if ("NoSuchKey".equals(e.errorResponse().code())) {
                return false;
            }
            throw e;
        }
    }

    // ---------------- 删除 ----------------

    /** 删除单个对象；key 不存在时 MinIO 也返回成功，天然幂等。 */
    public void delete(String key) throws Exception {
        if (key == null || key.isBlank()) {
            return;
        }
        minio.removeObject(RemoveObjectArgs.builder().bucket(cfg.getBucket()).object(key).build());
    }

    /** 批量删除，逐条容错：单个失败只记日志，不影响其他对象（删题目时清理图片用）。 */
    public void deleteAll(Collection<String> keys) {
        if (keys == null) {
            return;
        }
        for (String key : keys) {
            try {
                delete(key);
            } catch (Exception e) {
                log.warn("删除对象失败 key={} 原因={}", key, e.getMessage());
            }
        }
    }

    // ---------------- 内部 ----------------

    private String upload(String key, InputStream in, long size, String contentType) throws Exception {
        PutObjectArgs.Builder builder = PutObjectArgs.builder()
                .bucket(cfg.getBucket())
                .object(key)
                .contentType(contentType == null || contentType.isBlank()
                        ? "application/octet-stream" : contentType);
        if (size > 0) {
            // 已知大小：partSize 传 -1，由 SDK 决定单次还是分片
            builder.stream(in, size, -1);
        } else {
            // 未知大小：必须显式给分片大小
            builder.stream(in, -1, UNKNOWN_SIZE_PART);
        }
        minio.putObject(builder.build());
        return key;
    }

    /** 生成 q/2026/11/&lt;uuid&gt;.jpg 形式的 key，扩展名只保留白名单内的安全字符。 */
    private String buildKey(String prefix, String originalFilename) {
        return prefix + "/" + LocalDate.now().format(MONTH_PATH) + "/" + UUID.randomUUID()
                + extension(originalFilename);
    }

    private static String extension(String originalFilename) {
        if (originalFilename == null) {
            return "";
        }
        int dot = originalFilename.lastIndexOf('.');
        if (dot < 0 || dot == originalFilename.length() - 1) {
            return "";
        }
        String ext = originalFilename.substring(dot + 1).toLowerCase(Locale.ROOT);
        return ext.matches("[a-z0-9]{1,5}") ? "." + ext : "";
    }
}
