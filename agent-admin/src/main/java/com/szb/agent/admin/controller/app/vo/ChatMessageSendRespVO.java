package com.szb.agent.admin.controller.app.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 发送消息响应 VO (通常包含用户发送的消息实体和 AI 响应的消息实体)
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatMessageSendRespVO {

    /**
     * 发送的消息 (用户消息)
     */
    private Message send;

    /**
     * 接收的消息 (AI 消息)
     */
    private Message receive;

    /**
     * 消息内部结构
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Message {

        /**
         * 消息编号
         */
        private Long id;

        /**
         * 消息类型 (user, assistant)
         */
        private String type;

        /**
         * 聊天内容
         */
        private String content;

        /**
         * 推理内容 (深度思考内容)
         */
        private String reasoningContent;

        /**
         * 引用知识库段落编号列表
         */
        private List<Long> segmentIds;

        /**
         * 引用知识库段落详情列表
         */
        private List<ChatMessageRespVO.KnowledgeSegment> segments;

        /**
         * 联网搜索的网页内容列表
         */
        private List<ChatMessageRespVO.WebPage> webSearchPages;

        /**
         * 创建时间
         */
        private LocalDateTime createTime;
    }
}
