package com.szb.agent.admin.controller.admin.vo.mcp;

import com.szb.agent.admin.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

import static com.szb.agent.admin.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Data
@Schema(description = "管理后台 - AI MCP 服务分页 Request VO")
public class AiMcpServerPageReqVO extends PageParam {

    @Schema(description = "服务名称", example = "天气")
    private String name;

    @Schema(description = "传输协议类型：1=SSE, 2=Streamable HTTP, 3=Stdio", example = "1")
    private Integer transportType;

    @Schema(description = "连接状态：connected, disconnected, error", example = "connected")
    private String status;

    @Schema(description = "创建时间")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] createTime;

}
