package com.szb.agent.admin.websearch;


import com.szb.agent.admin.websearch.dto.AiWebSearchRequest;
import com.szb.agent.admin.websearch.dto.AiWebSearchResponse;

/**
 * 网络搜索客户端接口
 */
public interface AiWebSearchClient {

    /**
     * 网页搜索
     *
     * @param request 搜索请求
     * @return 搜索结果
     */
    AiWebSearchResponse search(AiWebSearchRequest request);

}
