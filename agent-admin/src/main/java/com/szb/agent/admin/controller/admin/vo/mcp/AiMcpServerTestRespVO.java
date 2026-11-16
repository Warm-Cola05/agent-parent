package com.szb.agent.admin.controller.admin.vo.mcp;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "管理后台 - AI MCP 服务连接测试 Response VO")
public class AiMcpServerTestRespVO {

    @Schema(description = "服务编号", example = "1")
    private Long id;

    @Schema(description = "服务名称", example = "天气查询服务")
    private String name;

    @Schema(description = "连接状态：connected, disconnected, error", example = "connected")
    private String status;

    @Schema(description = "服务提供的工具/能力清单", example = "[\"get_weather\", \"get_forecast\"]")
    private List<String> capabilities;

    @Schema(description = "最后连接测试时间")
    private LocalDateTime lastConnectDt;

    @Schema(description = "失败原因 (如果连接测试失败)")
    private String errorMsg;

}
