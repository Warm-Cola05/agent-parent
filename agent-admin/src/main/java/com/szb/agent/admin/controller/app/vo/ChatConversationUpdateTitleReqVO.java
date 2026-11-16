package com.szb.agent.admin.controller.app.vo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 修改会话标题请求 VO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatConversationUpdateTitleReqVO {

    /**
     * 会话 ID
     */
    @NotNull(message = "会话ID不能为空")
    private Long id;

    /**
     * 对话标题
     */
    @NotBlank(message = "对话标题不能为空")
    private String title;
}
