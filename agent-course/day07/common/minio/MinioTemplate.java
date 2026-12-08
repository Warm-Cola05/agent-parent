package com.szb.agent.admin.common.minio;

import io.minio.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import jakarta.annotation.PostConstruct;

import java.io.InputStream;

@Slf4j
@RequiredArgsConstructor
public class MinioTemplate {

    private final MinioProperties properties;
    private MinioClient minioClient;

    @PostConstruct
    public void init() {
        try {
            log.info("Initializing MinioClient with endpoint: {}", properties.getEndpoint());
            minioClient = MinioClient.builder()
                    .endpoint(properties.getEndpoint())
                    .credentials(properties.getAccessKey(), properties.getSecretKey())
                    .build();

            boolean exists = minioClient.bucketExists(
                    BucketExistsArgs.builder().bucket(properties.getBucketName()).build()
            );
            if (!exists) {
                log.info("Bucket '{}' does not exist, creating it...", properties.getBucketName());
                minioClient.makeBucket(
                        MakeBucketArgs.builder().bucket(properties.getBucketName()).build()
                );
            }

            // Apply public read policy (always ensure it is public read-only)
            String policy = "{\n" +
                    "  \"Version\": \"2012-10-17\",\n" +
                    "  \"Statement\": [\n" +
                    "    {\n" +
                    "      \"Effect\": \"Allow\",\n" +
                    "      \"Principal\": \"*\",\n" +
                    "      \"Action\": [\"s3:GetObject\"],\n" +
                    "      \"Resource\": [\"arn:aws:s3:::" + properties.getBucketName() + "/*\"]\n" +
                    "    }\n" +
                    "  ]\n" +
                    "}";
            minioClient.setBucketPolicy(
                    SetBucketPolicyArgs.builder()
                            .bucket(properties.getBucketName())
                            .config(policy)
                            .build()
            );
            log.info("Successfully set public read policy for bucket '{}'", properties.getBucketName());
        } catch (Exception e) {
            log.error("Failed to initialize MinIO client, please check credentials or connection status", e);
        }
    }

    /**
     * 上传文件到 MinIO 并返回公开可访问的 URL
     *
     * @param objectName  文件存储名称 (包括路径)
     * @param inputStream 输入流
     * @param size        文件大小
     * @param contentType 媒体文件类型
     * @return 公网可访问的 URL
     */
    public String uploadFile(String objectName, InputStream inputStream, long size, String contentType) {
        try {
            minioClient.putObject(
                    PutObjectArgs.builder()
                            .bucket(properties.getBucketName())
                            .object(objectName)
                            .stream(inputStream, size, -1)
                            .contentType(contentType)
                            .build()
            );
            // 拼装公开访问的链接
            String endpoint = properties.getEndpoint();
            if (!endpoint.endsWith("/")) {
                endpoint += "/";
            }
            return endpoint + properties.getBucketName() + "/" + objectName;
        } catch (Exception e) {
            log.error("Failed to upload file '{}' to MinIO", objectName, e);
            throw new RuntimeException("文件上传至对象存储失败: " + e.getMessage(), e);
        }
    }
}
