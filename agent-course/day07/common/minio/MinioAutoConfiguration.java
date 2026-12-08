package com.szb.agent.admin.common.minio;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(MinioProperties.class)
public class MinioAutoConfiguration {

    @Bean
    public MinioTemplate minioTemplate(MinioProperties properties) {
        return new MinioTemplate(properties);
    }
}
