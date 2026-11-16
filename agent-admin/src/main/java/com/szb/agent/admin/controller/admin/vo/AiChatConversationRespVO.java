package com.szb.agent.admin.controller.admin.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Schema(description = "管理后台 - AI 聊天会话 Response VO")
public class AiChatConversationRespVO {

    @Schema(description = "会话编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    private Long id;

    @Schema(description = "会话业务唯一编码", example = "code_xxx")
    private String code;

    @Schema(description = "用户编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "2048")
    private Long userId;

    @Schema(description = "对话标题", requiredMode = Schema.RequiredMode.REQUIRED, example = "关于劳动合同的法律咨询")
    private String title;

    @Schema(description = "角色编号", example = "888")
    private Long roleId;

    @Schema(description = "绑定角色名称", example = "智能法律顾问")
    private String roleName;

    @Schema(description = "是否置顶", example = "false")
    private Boolean pinned;

    @Schema(description = "置顶时间")
    private LocalDateTime pinnedTime;

    @Schema(description = "模型编号", example = "123")
    private Long modelId;

    @Schema(description = "模型标志", example = "gpt-4o")
    private String model;

    @Schema(description = "角色设定", example = "你是一个专业的法律助手")
    private String systemMessage;

    @Schema(description = "温度参数", example = "0.7")
    private Double temperature;

    @Schema(description = "单条回复的最大 Token 数量", example = "2048")
    private Integer maxTokens;

    @Schema(description = "上下文的最大 Message 数量", example = "10")
    private Integer maxContexts;

    @Schema(description = "创建时间", requiredMode = Schema.RequiredMode.REQUIRED)
    private LocalDateTime createTime;
}
