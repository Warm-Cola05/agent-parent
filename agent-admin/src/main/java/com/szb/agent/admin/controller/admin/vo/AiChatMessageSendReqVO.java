package com.szb.agent.admin.controller.admin.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

@Schema(description = "管理后台 - AI 聊天消息发送 Request VO")
@Data
public class AiChatMessageSendReqVO {

    @Schema(description = "聊天对话编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    @NotNull(message = "聊天对话编号不能为空")
    private Long conversationId;

    @Schema(description = "聊天内容", requiredMode = Schema.RequiredMode.REQUIRED, example = "帮我写个 Java 算法")
    @NotEmpty(message = "聊天内容不能为空")
    private String content;

    @Schema(description = "是否携带上下文", example = "true")
    private Boolean useContext;

    @Schema(description = "是否联网搜索", example = "true")
    private Boolean useSearch;

    @Schema(description = "是否开启深度思考", example = "true")
    private Boolean useReasoning;

    @Schema(description = "是否开启智能体 Planning + ReAct 自主任务执行模式", example = "true")
    private Boolean usePlan;

    @Schema(description = "指定执行的有环工作流模版 ID", example = "1")
    private Long graphId;

    @Schema(description = "附件 URL 数组", example = "https://www.iocoder.cn/1.png")
    private List<String> attachmentUrls;

}
