package com.szb.agent.admin.controller.app.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 聊天消息响应 VO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatMessageRespVO {

    /**
     * 消息编号
     */
    private Long id;

    /**
     * 对话会话编号
     */
    private Long conversationId;

    /**
     * 回复消息编号 (若有)
     */
    private Long replyId;

    /**
     * 消息类型 (user, assistant, system 等)
     */
    private String type;

    /**
     * 用户编号
     */
    private Long userId;

    /**
     * 角色编号
     */
    private Long roleId;

    /**
     * 角色名称
     */
    private String roleName;

    /**
     * 模型编号
     */
    private Long modelId;

    /**
     * 模型标志
     */
    private String model;

    /**
     * 聊天内容
     */
    private String content;

    /**
     * 推理内容 (深度思考内容)
     */
    private String reasoningContent;

    /**
     * 是否携带上下文
     */
    private Boolean useContext;

    /**
     * 引用知识库切片编号列表
     */
    private List<Long> segmentIds;

    /**
     * 引用知识库切片详细内容
     */
    private List<KnowledgeSegment> segments;

    /**
     * 联网搜索的网页内容列表
     */
    private List<WebPage> webSearchPages;

    /**
     * 附件 URL 列表
     */
    private List<String> attachmentUrls;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 知识库段落/切片
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class KnowledgeSegment {
        private Long id;
        private String content;
        private Long documentId;
        private String documentName;
    }

    /**
     * 联网搜索页面
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class WebPage {
        private String name;
        private String url;
        private String snippet;
    }
}
