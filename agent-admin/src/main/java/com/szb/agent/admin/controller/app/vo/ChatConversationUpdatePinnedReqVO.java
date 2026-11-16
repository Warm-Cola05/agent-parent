package com.szb.agent.admin.controller.app.vo;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 修改会话置顶状态请求 VO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatConversationUpdatePinnedReqVO {

    /**
     * 会话 ID
     */
    @NotNull(message = "会话ID不能为空")
    private Long id;

    /**
     * 是否置顶
     */
    @NotNull(message = "置顶状态不能为空")
    private Boolean pinned;
}
