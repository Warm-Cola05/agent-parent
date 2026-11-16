package com.szb.agent.admin.controller.admin.vo.mcp;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "管理后台 - 调试执行 MCP 工具 Request VO")
public class McpToolExecuteReqVO {

    @NotBlank(message = "客户端名称不能为空")
    @Schema(description = "客户端注册标识或简短名称", example = "legalServer", requiredMode = Schema.RequiredMode.REQUIRED)
    private String clientName;

    @NotBlank(message = "工具名称不能为空")
    @Schema(description = "调用的工具函数名", example = "queryLegalTemplate", requiredMode = Schema.RequiredMode.REQUIRED)
    private String toolName;

    @Schema(description = "调用入参 (JSON 格式字符串)", example = "{\"templateName\": \"劳动合同\"}")
    private String arguments;
}
