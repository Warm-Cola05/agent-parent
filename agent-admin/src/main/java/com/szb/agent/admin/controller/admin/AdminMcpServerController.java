package com.szb.agent.admin.controller.admin;

import com.szb.agent.admin.common.pojo.CommonResult;
import com.szb.agent.admin.common.pojo.PageResult;
import com.szb.agent.admin.controller.admin.vo.mcp.AiMcpServerPageReqVO;
import com.szb.agent.admin.controller.admin.vo.mcp.AiMcpServerSaveReqVO;
import com.szb.agent.admin.controller.admin.vo.mcp.AiMcpServerTestRespVO;
import com.szb.agent.admin.domain.AiMcpServer;
import com.szb.agent.admin.service.AiMcpServerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.List;

/**
 * 管理后台 - AI MCP 服务集成与管理
 */
@Tag(name = "管理后台 - AI MCP 服务管理")
@RestController
@RequestMapping({"/admin/mcp-server", "/mcp-server", "/admin/chat/mcp-server"})
public class AdminMcpServerController {

    @Resource
    private AiMcpServerService mcpServerService;

    @PostMapping({"", "/create"})
    @Operation(summary = "创建 MCP 服务")
    public Mono<CommonResult<Long>> createMcpServer(@Valid @RequestBody AiMcpServerSaveReqVO createReqVO) {
        return Mono.fromCallable(() -> CommonResult.success(mcpServerService.createMcpServer(createReqVO)))
                .subscribeOn(Schedulers.boundedElastic());
    }

    @PutMapping({"/{id}", "/update"})
    @Operation(summary = "修改 MCP 服务")
    public Mono<CommonResult<Boolean>> updateMcpServer(
            @PathVariable(value = "id", required = false) Long pathId,
            @Valid @RequestBody AiMcpServerSaveReqVO updateReqVO) {
        if (pathId != null && updateReqVO.getId() == null) {
            updateReqVO.setId(pathId);
        }
        return Mono.fromCallable(() -> {
            mcpServerService.updateMcpServer(updateReqVO);
            return CommonResult.success(true);
        }).subscribeOn(Schedulers.boundedElastic());
    }

    @DeleteMapping({"/{id}", "/delete"})
    @Operation(summary = "删除 MCP 服务")
    public Mono<CommonResult<Boolean>> deleteMcpServer(
            @PathVariable(value = "id", required = false) Long pathId,
            @RequestParam(value = "id", required = false) Long queryId) {
        Long targetId = pathId != null ? pathId : queryId;
        return Mono.fromCallable(() -> {
            mcpServerService.deleteMcpServer(targetId);
            return CommonResult.success(true);
        }).subscribeOn(Schedulers.boundedElastic());
    }

    @GetMapping({"/{id}", "/get"})
    @Operation(summary = "获得 MCP 服务详情")
    public Mono<CommonResult<AiMcpServer>> getMcpServer(
            @PathVariable(value = "id", required = false) Long pathId,
            @RequestParam(value = "id", required = false) Long queryId) {
        Long targetId = pathId != null ? pathId : queryId;
        return Mono.fromCallable(() -> CommonResult.success(mcpServerService.getMcpServer(targetId)))
                .subscribeOn(Schedulers.boundedElastic());
    }

    @GetMapping("/page")
    @Operation(summary = "分页查询 MCP 服务列表")
    public Mono<CommonResult<PageResult<AiMcpServer>>> getMcpServerPage(@Valid AiMcpServerPageReqVO pageReqVO) {
        return Mono.fromCallable(() -> CommonResult.success(mcpServerService.getMcpServerPage(pageReqVO)))
                .subscribeOn(Schedulers.boundedElastic());
    }

    @GetMapping("/list")
    @Operation(summary = "获得全部已启用的 MCP 服务列表（供角色绑定下拉选择）")
    public Mono<CommonResult<List<AiMcpServer>>> getMcpServerList() {
        return Mono.fromCallable(() -> CommonResult.success(mcpServerService.getMcpServerList()))
                .subscribeOn(Schedulers.boundedElastic());
    }

    @PostMapping({"/{id}/test-connection", "/test-connection"})
    @Operation(summary = "测试 MCP 服务连接并获取工具清单")
    public Mono<CommonResult<AiMcpServerTestRespVO>> testConnection(
            @PathVariable(value = "id", required = false) Long pathId,
            @RequestParam(value = "id", required = false) Long queryId) {
        Long targetId = pathId != null ? pathId : queryId;
        return Mono.fromCallable(() -> CommonResult.success(mcpServerService.testConnection(targetId)))
                .subscribeOn(Schedulers.boundedElastic());
    }
}
