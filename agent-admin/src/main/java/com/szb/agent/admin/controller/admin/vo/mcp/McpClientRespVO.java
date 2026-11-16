package com.szb.agent.admin.controller.admin.vo.mcp;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "管理后台 - MCP 客户端信息与导出工具列表 Response VO")
public class McpClientRespVO {

    @Schema(description = "客户端注册唯一标识名称", example = "agent-admin - legalServer")
    private String clientName;

    @Schema(description = "简短配置名称", example = "legalServer")
    private String simpleName;

    @Schema(description = "服务端名称", example = "enterprise-legal-mcp-server")
    private String serverName;

    @Schema(description = "服务端协议版本", example = "1.0.0")
    private String serverVersion;

    @Schema(description = "导出可调用的 MCP 工具列表")
    private List<McpToolVO> tools;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "MCP 工具元数据")
    public static class McpToolVO {

        @Schema(description = "工具唯一函数名", example = "queryLegalTemplate")
        private String name;

        @Schema(description = "工具功能描述", example = "根据模板名称查询标准的法律文书模板")
        private String description;

        @Schema(description = "输入参数 JSON Schema 规范")
        private String inputSchema;
    }
}
