package com.szb.agent.admin.common.minio;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "minio")
public class MinioProperties {

    /**
     * MinIO 服务端终结点 (e.g. http://localhost:9000)
     */
    private String endpoint;

    /**
     * 访问 Key
     */
    private String accessKey;

    /**
     * 秘钥
     */
    private String secretKey;

    /**
     * 存储桶名称
     */
    private String bucketName = "agent-assets";

}
