package com.szb.agent.admin.controller.admin.vo;

import com.szb.agent.admin.websearch.dto.AiWebSearchResponse;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

@Schema(description = "管理后台 - AI 聊天消息新增/保存 Request VO")
@Data
public class AiChatMessageSaveReqVo {

    @Schema(description = "消息编号（更新用）", example = "1024")
    private Long id;

    @Schema(description = "消息业务唯一编码", example = "182736452819283746")
    private String code;

    @Schema(description = "对话编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "2048")
    @NotNull(message = "对话编号不能为空")
    private Long conversationId;

    @Schema(description = "回复消息编号", example = "1024")
    private Long replyId;

    @Schema(description = "模型标志", example = "qwen-plus")
    private String model;

    @Schema(description = "模型编号", example = "1")
    private Long modelId;

    @Schema(description = "角色编号", example = "1")
    private Long roleId;

    @Schema(description = "消息类型（如 user / assistant / system）", requiredMode = Schema.RequiredMode.REQUIRED, example = "user")
    @NotEmpty(message = "消息类型不能为空")
    private String type;

    @Schema(description = "用户编号", example = "100")
    private Long userId;

    @Schema(description = "聊天内容", requiredMode = Schema.RequiredMode.REQUIRED, example = "你好，请介绍一下你自己")
    @NotEmpty(message = "聊天内容不能为空")
    private String content;

    @Schema(description = "推理内容", example = "思考过程...")
    private String reasoningContent;

    @Schema(description = "是否携带上下文", example = "true")
    private Boolean useContext;

    @Schema(description = "知识库段落编号数组", example = "[1, 2, 3]")
    private List<Long> segmentIds;

    @Schema(description = "联网搜索的网页内容数组")
    private List<AiWebSearchResponse.WebPage> webSearchPages;

    @Schema(description = "附件 URL 数组", example = "[\"https://example.com/file.pdf\"]")
    private List<String> attachmentUrls;

}
