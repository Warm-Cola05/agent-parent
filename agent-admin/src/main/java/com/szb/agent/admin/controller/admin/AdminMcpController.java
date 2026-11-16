package com.szb.agent.admin.controller.admin;

import com.szb.agent.admin.common.pojo.CommonResult;
import com.szb.agent.admin.controller.admin.vo.mcp.McpClientRespVO;
import com.szb.agent.admin.controller.admin.vo.mcp.McpToolExecuteReqVO;
import com.szb.agent.admin.service.AiMcpService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.List;

/**
 * 管理后台 - AI MCP 客户端管理与工具调试
 */
@Tag(name = "管理后台 - AI MCP 客户端管理")
@RestController
@RequestMapping("/admin/chat/mcp")
public class AdminMcpController {

    @Resource
    private AiMcpService mcpService;

    /**
     * 查询当前已连接的 MCP 客户端列表及其导出的全部工具元数据
     *
     * @return 客户端与工具清单
     */
    @GetMapping("/clients")
    @Operation(summary = "获得已连接的 MCP 客户端与工具列表")
    public Mono<CommonResult<List<McpClientRespVO>>> getConnectedMcpClients() {
        return Mono.fromCallable(() -> CommonResult.success(mcpService.getConnectedMcpClients()))
                .subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 调试/测试执行指定的 MCP 远程工具
     *
     * @param executeReqVO 执行参数 (包含 clientName, toolName, arguments)
     * @return 工具执行响应文本
     */
    @PostMapping("/execute")
    @Operation(summary = "调试执行指定的 MCP 工具")
    public Mono<CommonResult<String>> executeMcpTool(@Valid @RequestBody McpToolExecuteReqVO executeReqVO) {
        return Mono.fromCallable(() -> CommonResult.success(mcpService.executeMcpTool(executeReqVO)))
                .subscribeOn(Schedulers.boundedElastic());
    }
}
