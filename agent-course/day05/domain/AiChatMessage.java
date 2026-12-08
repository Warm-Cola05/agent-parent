package com.szb.agent.admin.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.szb.agent.admin.websearch.dto.AiWebSearchResponse;
import com.szb.agent.admin.common.pojo.BaseEntity;
import com.szb.agent.admin.common.type.LongListTypeHandler;
import com.szb.agent.admin.common.type.StringListTypeHandler;
import lombok.*;

import java.util.List;

/**
 * AI Chat 消息
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
@TableName(value = "ai_chat_message", autoResultMap = true)
public class AiChatMessage extends BaseEntity {
    /**
     * 编号，作为每条聊天记录的唯一标识符
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 消息业务唯一编码
     */
    private String code;

    /**
     * 对话编号
     * <p>
     * 关联 {@link AiChatConversation#getId()} 字段
     */
    private Long conversationId;
    /**
     * 回复消息编号
     * <p>
     * 关联 {@link #id} 字段
     * <p>
     * 大模型回复的消息编号，用于“问答”的关联
     */
    private Long replyId;
    /**
     * 模型标志
     *
     * 冗余 {@link AiModel#getModel()}
     */
    private String model;
    /**
     * 模型编号
     *
     * 关联 {@link AiModel#getId()} 字段
     */
    private Long modelId;
    /**
     * 角色编号
     *
     * 关联 {@link AiChatRole#getId()} 字段
     */
    private Long roleId;
    /**
     * 消息类型
     * <p>
     * 也等价于 OpenAPI 的 role 字段
     * <p>
     * 枚举 {@link org.springframework.ai.chat.messages.MessageType}
     */
    private String type;
    /**
     * 用户编号
     * <p>
     * 关联 AdminUserDO 的 userId 字段
     */
    private Long userId;
    /**
     * 聊天内容
     */
    private String content;
    /**
     * 推理内容
     */
    private String reasoningContent;
    /**
     * 是否携带上下文
     */
    private Boolean useContext;

    /**
     * 知识库段落编号数组
     *
     * 关联 {@link AiKnowledgeSegment#getId()} 字段
     */
    @TableField(typeHandler = LongListTypeHandler.class)
    private List<Long> segmentIds;

    /**
     * 联网搜索的网页内容数组
     */
    @TableField(typeHandler = JacksonTypeHandler.class)
    private List<AiWebSearchResponse.WebPage> webSearchPages;

    /**
     * 附件 URL 数组
     */
    @TableField(typeHandler = StringListTypeHandler.class)
    private List<String> attachmentUrls;

}
