package com.szb.agent.admin.controller.app.vo;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 新建会话请求 VO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatConversationCreateReqVO {

    /**
     * 角色编号
     */
    @NotNull(message = "角色编号不能为空")
    private Long roleId;

    /**
     * 模型编号
     */
    private Long modelId;

    /**
     * 模型标识 (如 gpt-4o, deepseek-chat)
     */
    private String model;

    /**
     * 会话标题 (可选，不传时系统自动生成)
     */
    private String title;

    /**
     * 角色设定 (可选)
     */
    private String systemMessage;

    /**
     * 温度参数 (可选)
     */
    private Double temperature;

    /**
     * 单条回复最大 Token 数 (可选)
     */
    private Integer maxTokens;

    /**
     * 上下文最大消息数 (可选)
     */
    private Integer maxContexts;
}
