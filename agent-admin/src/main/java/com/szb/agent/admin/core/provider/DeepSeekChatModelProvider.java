package com.szb.agent.admin.core.provider;

import com.szb.agent.admin.common.enums.AiPlatformEnum;
import com.szb.agent.admin.domain.AiModel;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.deepseek.DeepSeekChatModel;
import org.springframework.ai.deepseek.DeepSeekChatOptions;
import org.springframework.ai.deepseek.api.DeepSeekApi;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.stereotype.Component;

/**
 * DeepSeek 模型策略构建实现
 */
@Component
public class DeepSeekChatModelProvider implements ChatModelProvider {

    private final ToolCallingManager toolCallingManager;
    private final org.springframework.web.reactive.function.client.WebClient.Builder webClientBuilder;

    public DeepSeekChatModelProvider(ToolCallingManager toolCallingManager,
                                     org.springframework.web.reactive.function.client.WebClient.Builder webClientBuilder) {
        this.toolCallingManager = toolCallingManager;
        this.webClientBuilder = webClientBuilder;
    }

    @Override
    public boolean supports(AiPlatformEnum platform) {
        return platform == AiPlatformEnum.DEEP_SEEK;
    }

    @Override
    public ChatModel buildChatModel(AiModel aiModel) {
        DeepSeekApi deepSeekApi = DeepSeekApi.builder()
                .apiKey(aiModel.getApikey())
                .webClientBuilder(webClientBuilder)
                .build();
        DeepSeekChatOptions chatOptions = DeepSeekChatOptions.builder()
                .model(aiModel.getModel())
                .temperature(aiModel.getTemperature())
                .build();

        return DeepSeekChatModel.builder()
                .deepSeekApi(deepSeekApi)
                .defaultOptions(chatOptions)
                .toolCallingManager(toolCallingManager)
                .build();
    }
}
