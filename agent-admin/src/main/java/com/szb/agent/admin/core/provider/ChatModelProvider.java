package com.szb.agent.admin.core.provider;

import com.szb.agent.admin.common.enums.AiPlatformEnum;
import com.szb.agent.admin.domain.AiModel;
import org.springframework.ai.chat.model.ChatModel;

/**
 * ChatModel 模型策略构建接口 (消灭 Switch-Case 违背 OCP)
 */
public interface ChatModelProvider {

    /**
     * 判断当前 Provider 是否支持指定的 AI 平台类型
     */
    boolean supports(AiPlatformEnum platform);

    /**
     * 构建具体的 Spring AI ChatModel 客户端实例
     */
    ChatModel buildChatModel(AiModel aiModel);

}
