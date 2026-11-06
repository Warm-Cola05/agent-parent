package com.szb.agent.admin.domain;

import com.baomidou.mybatisplus.annotation.*;
import com.szb.agent.admin.common.pojo.BaseEntity;
import lombok.*;

import java.time.LocalDateTime;

/**
 * AI Chat 对话
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
@TableName("ai_chat_conversation")
public class AiChatConversation extends BaseEntity {

    public static final String TITLE_DEFAULT = "新对话";

    /**
     * ID 编号，自增
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 会话业务唯一编码
     */
    private String code;

    /**
     * 用户编号
     * <p>
     * 关联  的 userId 字段
     */
    private Long userId;

    /**
     * 对话标题
     * <p>
     * 默认由系统自动生成，可用户手动修改
     */
    private String title;

    /**
     * 角色编号
     *
     * 关联 {@link AiChatRole#getId()}
     */
    private Long roleId;

    /**
     * 是否置顶
     */
    private Boolean pinned;

    /**
     * 置顶时间
     */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime pinnedTime;

    /**
     * 模型编号
     *
     */
    private Long modelId;

    /**
     * 模型标志
     *
     */
    private String model;

    // ========== 对话配置 ==========

    /**
     * 角色设定
     */
    private String systemMessage;
    /**
     * 温度参数
     * <p>
     * 用于调整生成回复的随机性和多样性程度：较低的温度值会使输出更收敛于高频词汇，较高的则增加多样性
     */
    private Double temperature;
    /**
     * 单条回复的最大 Token 数量
     */
    private Integer maxTokens;
    /**
     * 上下文的最大 Message 数量
     */
    private Integer maxContexts;
}
