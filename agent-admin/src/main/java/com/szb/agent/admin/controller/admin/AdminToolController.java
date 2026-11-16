package com.szb.agent.admin.controller.admin;

import com.szb.agent.admin.common.pojo.CommonResult;
import com.szb.agent.admin.common.pojo.PageResult;
import com.szb.agent.admin.controller.admin.vo.AiToolPageReqVO;
import com.szb.agent.admin.controller.admin.vo.AiToolSaveReqVO;
import com.szb.agent.admin.domain.AiTool;
import com.szb.agent.admin.service.AiToolService;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

/**
 * 管理后台 - AI 工具管理
 */
@RestController
@RequestMapping("/admin/chat/tool")
public class AdminToolController {

    @Resource
    private AiToolService toolService;

    /**
     * 创建 AI 工具
     * @param createReqVO 创建参数
     * @return 新创建的工具 ID
     */
    @PostMapping("/create")
    public Mono<CommonResult<Long>> createTool(@Valid @RequestBody AiToolSaveReqVO createReqVO) {
        return Mono.just(CommonResult.success(toolService.createTool(createReqVO)));
    }

    /**
     * 更新 AI 工具信息
     * @param updateReqVO 更新参数
     * @return 更新成功标识
     */
    @PutMapping("/update")
    public Mono<CommonResult<Boolean>> updateTool(@Valid @RequestBody AiToolSaveReqVO updateReqVO) {
        toolService.updateTool(updateReqVO);
        return Mono.just(CommonResult.success(true));
    }

    /**
     * 删除指定的 AI 工具
     * @param id 工具 ID
     * @return 删除成功标识
     */
    @DeleteMapping("/delete")
    public Mono<CommonResult<Boolean>> deleteTool(@RequestParam("id") Long id) {
        toolService.deleteTool(id);
        return Mono.just(CommonResult.success(true));
    }

    /**
     * 获取指定的 AI 工具详情
     * @param id 工具 ID
     * @return 工具详情信息
     */
    @GetMapping("/get")
    public Mono<CommonResult<AiTool>> getTool(@RequestParam("id") Long id) {
        return Mono.just(CommonResult.success(toolService.getTool(id)));
    }

    /**
     * 分页查询 AI 工具列表
     * @param pageReqVO 分页查询过滤参数
     * @return 分页列表数据
     */
    @GetMapping("/page")
    public Mono<CommonResult<PageResult<AiTool>>> getToolPage(@Valid AiToolPageReqVO pageReqVO) {
        return Mono.just(CommonResult.success(toolService.getToolPage(pageReqVO)));
    }
}
