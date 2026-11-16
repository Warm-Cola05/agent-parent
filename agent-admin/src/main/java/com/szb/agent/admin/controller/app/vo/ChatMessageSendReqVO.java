package com.szb.agent.admin.controller.app.vo;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 发送消息请求 VO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatMessageSendReqVO {

    /**
     * 聊天对话会话编号
     */
    @NotNull(message = "聊天对话会话编号不能为空")
    private Long conversationId;

    /**
     * 聊天内容
     */
    @NotEmpty(message = "聊天内容不能为空")
    private String content;

    /**
     * 是否携带上下文
     */
    private Boolean useContext;

    /**
     * 是否联网搜索
     */
    private Boolean useSearch;

    /**
     * 是否开启深度思考
     */
    private Boolean useReasoning;

    /**
     * 是否开启智能体 Planning + ReAct 自主任务执行模式
     */
    private Boolean usePlan;

    /**
     * 指定执行的有环工作流模版 ID
     */
    private Long graphId;

    /**
     * 附件 URL 数组
     */
    private List<String> attachmentUrls;
}
