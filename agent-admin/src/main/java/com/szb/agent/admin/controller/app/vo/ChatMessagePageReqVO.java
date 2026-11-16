package com.szb.agent.admin.controller.app.vo;

import com.szb.agent.admin.common.pojo.PageParam;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 聊天消息分页请求 VO
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class ChatMessagePageReqVO extends PageParam {

    /**
     * 对话会话编号
     */
    @NotNull(message = "对话会话编号不能为空")
    private Long conversationId;
}
