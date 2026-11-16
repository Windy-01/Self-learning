package com._work.selflearning.dto;

/** 上传成功后的图片：key 用于落库，url 用于直接预览。 */
public record UploadedImage(String key, String url) {
}
