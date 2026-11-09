package com.szb.agent.admin.core.provider;

import com.alibaba.cloud.ai.dashscope.api.DashScopeApi;
import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatModel;
import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatOptions;
import com.szb.agent.admin.common.enums.AiPlatformEnum;
import com.szb.agent.admin.domain.AiModel;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.stereotype.Component;

/**
 * 阿里通义千问 (DashScope) 模型策略构建实现
 */
@Component
public class DashScopeChatModelProvider implements ChatModelProvider {

    private final ToolCallingManager toolCallingManager;
    private final org.springframework.web.reactive.function.client.WebClient.Builder webClientBuilder;

    public DashScopeChatModelProvider(ToolCallingManager toolCallingManager,
                                     org.springframework.web.reactive.function.client.WebClient.Builder webClientBuilder) {
        this.toolCallingManager = toolCallingManager;
        this.webClientBuilder = webClientBuilder;
    }

    @Override
    public boolean supports(AiPlatformEnum platform) {
        return platform == AiPlatformEnum.DASHSCOPE;
    }

    @Override
    public ChatModel buildChatModel(AiModel aiModel) {
        DashScopeApi dashScopeApi = DashScopeApi.builder()
                .apiKey(aiModel.getApikey())
                .webClientBuilder(webClientBuilder)
                .build();
        DashScopeChatOptions chatOptions = DashScopeChatOptions.builder()
                .model(aiModel.getModel())
                .temperature(aiModel.getTemperature())
                .build();

        return DashScopeChatModel.builder()
                .dashScopeApi(dashScopeApi)
                .defaultOptions(chatOptions)
                .toolCallingManager(toolCallingManager)
                .build();
    }
}
