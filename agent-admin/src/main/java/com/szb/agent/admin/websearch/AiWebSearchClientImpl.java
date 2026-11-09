package com.szb.agent.admin.websearch;

import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import cn.hutool.http.HttpStatus;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.szb.agent.admin.config.WebSearchProperties;
import com.szb.agent.admin.websearch.dto.AiWebSearchRequest;
import com.szb.agent.admin.websearch.dto.AiWebSearchResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;

/**
 * 基于博查平台 {@link AiWebSearchClient} 实现类
 *
 * @see <a href="https://open.bochaai.com/overview">博查 AI 开放平台</a>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AiWebSearchClientImpl implements AiWebSearchClient {

    private final ObjectMapper objectMapper;
    private final WebSearchProperties webSearchProperties;

    /**
     * 执行网页实时检索
     *
     * @param request 搜索请求对象（包含重写后的检索关键词query、检索条数等参数）
     * @return AiWebSearchResponse 搜索结果；异常时返回空结果容器(total=0，lists为空集合)，不会返回null
     */
    @Override
    public AiWebSearchResponse search(AiWebSearchRequest request) {
        long startTs = System.currentTimeMillis();
        String query = request.getQuery();
        log.info("【网页检索】开始调用搜索引擎API，检索query: [{}]", query);

        // ========= 入参校验：查询词为空，直接返回空结果，避免无效调用第三方API，节省费用 =========
        if (query == null || query.isBlank()) {
            log.warn("【网页检索】检索关键词为空，跳过搜索调用");
            return buildEmptyResponse();
        }

        try {
            // 将搜索请求序列化为JSON请求体
            String requestBody;
            try {
                requestBody = objectMapper.writeValueAsString(request);
            } catch (JsonProcessingException e) {
                log.error("【网页检索】请求对象序列化失败", e);
                return buildEmptyResponse();
            }

            // Hutool POST 请求
            try (HttpResponse response = HttpRequest.post(webSearchProperties.getUrl())
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + webSearchProperties.getApiKey())
                    .body(requestBody)
                    // 超时配置：连接5s，读取15s，按需调整
                    .timeout(15000)
                    .execute()) {

                // 判断HTTP响应状态
                if (response.getStatus() == HttpStatus.HTTP_OK) {
                    String respBody = response.body();
                    if (respBody == null || respBody.isBlank()) {
                        log.warn("【网页检索】API返回200OK，但响应体为空");
                        return buildEmptyResponse();
                    }
                    // 反序列化搜索结果
                    AiWebSearchResponse result = objectMapper.readValue(respBody, AiWebSearchResponse.class);
                    long costMs = System.currentTimeMillis() - startTs;
                    log.info("【网页检索】调用成功，耗时:{}ms，检索结果条数:{}", costMs, result.getTotal());
                    return result;
                } else {
                    // HTTP非200状态（401鉴权失败/429限流/500服务异常）
                    log.error("【网页检索】API返回非200状态码，status:{}", response.getStatus());
                    return buildEmptyResponse();
                }
            }
        }
        catch (JsonProcessingException e) {
            // JSON序列化/反序列化失败
            log.error("【网页检索】JSON解析失败", e);
        } catch (cn.hutool.http.HttpException e) {
            // Hutool网络异常：超时、连接失败、DNS错误等
            log.error("【网页检索】网络请求异常", e);
        }
        catch (Exception e) {
            // 兜底捕获所有未知异常，防止异常向上抛出打断对话主流程
            log.error("【网页检索】网页检索发生未知异常", e);
        }

        // ========= 容错兜底：任何异常都返回空结果容器 =========
        return buildEmptyResponse();
    }

    /**
     * 构造空搜索响应对象，防止上层NPE，保证结构稳定
     *
     * @return 空结果：total=0，lists为空ArrayList（不是null）
     */
    private AiWebSearchResponse buildEmptyResponse() {
        AiWebSearchResponse emptyResp = new AiWebSearchResponse();
        emptyResp.setTotal(0L);
        emptyResp.setLists(new ArrayList<>());
        return emptyResp;
    }
}
