package com.szb.agent.admin.controller.app.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 会话详情及列表响应 VO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatConversationRespVO {

    /**
     * 会话 ID
     */
    private Long id;

    /**
     * 用户编号
     */
    private Long userId;

    /**
     * 会话标题
     */
    private String title;

    /**
     * 角色编号
     */
    private Long roleId;

    /**
     * 是否置顶
     */
    private Boolean pinned;

    /**
     * 置顶时间
     */
    private LocalDateTime pinnedTime;

    /**
     * 模型编号
     */
    private Long modelId;

    /**
     * 模型标志
     */
    private String model;

    /**
     * 角色设定
     */
    private String systemMessage;

    /**
     * 温度参数
     */
    private Double temperature;

    /**
     * 单条回复最大 Token 数
     */
    private Integer maxTokens;

    /**
     * 上下文最大消息数
     */
    private Integer maxContexts;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;
}
