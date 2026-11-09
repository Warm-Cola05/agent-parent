package com.szb.agent.admin.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 网页实时搜索工具配置属性类
 */
@Data
@ConfigurationProperties(prefix = "web-search")
public class WebSearchProperties {

    /**
     * 是否启用网页实时搜索工具
     */
    private boolean enable = true;

    /**
     * 博查 API Key
     */
    private String apiKey;

    /**
     * 博查搜索 API 地址
     */
    private String url = "https://api.bochaai.com/v1/web-search";

}
