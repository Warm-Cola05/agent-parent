package com.szb.agent.admin.controller.admin.vo.mcp;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;
import java.util.Map;

@Data
@Schema(description = "管理后台 - AI MCP 服务新增/修改 Request VO")
public class AiMcpServerSaveReqVO {

    @Schema(description = "服务编号（更新时必填）", example = "1")
    private Long id;

    @Schema(description = "服务名称", requiredMode = Schema.RequiredMode.REQUIRED, example = "天气查询服务")
    @NotEmpty(message = "服务名称不能为空")
    private String name;

    @Schema(description = "服务描述", example = "提供全球天气数据查询能力")
    private String description;

    @Schema(description = "传输协议类型：1=SSE, 2=Streamable HTTP, 3=Stdio", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "传输协议类型不能为空")
    private Integer transportType;

    @Schema(description = "端点地址 (SSE / Streamable HTTP)", example = "https://mcp-weather.example.com/sse")
    private String endpoint;

    @Schema(description = "启动命令 (Stdio)", example = "npx")
    private String command;

    @Schema(description = "命令参数数组 (Stdio)", example = "[\"-y\", \"@modelcontextprotocol/server-filesystem\", \"/data/workspace\"]")
    private List<String> args;

    @Schema(description = "环境变量键值对 (Stdio)", example = "{\"NODE_ENV\": \"production\"}")
    private Map<String, String> envVars;

    @Schema(description = "认证方式：0=无认证, 1=API Key, 2=Bearer, 3=OAuth", example = "1")
    private Integer authType;

    @Schema(description = "认证配置 (根据 authType 填写)", example = "{\"key\": \"X-API-Key\", \"value\": \"xxx\"}")
    private Map<String, Object> authConfig;

}
