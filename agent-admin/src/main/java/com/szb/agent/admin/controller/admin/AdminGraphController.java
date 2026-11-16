package com.szb.agent.admin.controller.admin;

import com.szb.agent.admin.common.pojo.CommonResult;
import com.szb.agent.admin.common.pojo.PageResult;
import com.szb.agent.admin.controller.admin.vo.graph.*;
import com.szb.agent.admin.domain.AiGraphCheckpoint;
import com.szb.agent.admin.domain.AiGraphExecution;
import com.szb.agent.admin.domain.AiGraphTemplate;
import com.szb.agent.admin.service.AiGraphService;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * 管理后台 - AI 智能体工作流编排管理
 */
@RestController
@RequestMapping("/admin/chat/graph")
public class AdminGraphController {

    @Resource
    private AiGraphService graphService;

    /**
     * 创建工作流模板
     * @param createReqVO 创建参数
     * @return 新创建的工作流模板 ID
     */
    @PostMapping("/create")
    public Mono<CommonResult<Long>> createGraphTemplate(@Valid @RequestBody AiGraphTemplateSaveReqVO createReqVO) {
        return Mono.just(CommonResult.success(graphService.createGraphTemplate(createReqVO)));
    }

    /**
     * 更新工作流模板
     * @param updateReqVO 更新参数
     * @return 更新成功标识
     */
    @PutMapping("/update")
    public Mono<CommonResult<Boolean>> updateGraphTemplate(@Valid @RequestBody AiGraphTemplateSaveReqVO updateReqVO) {
        graphService.updateGraphTemplate(updateReqVO);
        return Mono.just(CommonResult.success(true));
    }

    /**
     * 删除指定的工作流模板
     * @param id 工作流模板 ID
     * @return 删除成功标识
     */
    @DeleteMapping("/delete")
    public Mono<CommonResult<Boolean>> deleteGraphTemplate(@RequestParam("id") Long id) {
        graphService.deleteGraphTemplate(id);
        return Mono.just(CommonResult.success(true));
    }

    /**
     * 获取指定工作流模板的详情
     * @param id 工作流模板 ID
     * @return 工作流模板基本信息
     */
    @GetMapping("/get")
    public Mono<CommonResult<AiGraphTemplate>> getGraphTemplate(@RequestParam("id") Long id) {
        return Mono.just(CommonResult.success(graphService.getGraphTemplate(id)));
    }

    /**
     * 分页查询工作流模板列表
     * @param pageReqVO 分页查询过滤参数
     * @return 分页模板数据列表
     */
    @GetMapping("/page")
    public Mono<CommonResult<PageResult<AiGraphTemplate>>> getGraphTemplatePage(@Valid AiGraphTemplatePageReqVO pageReqVO) {
        return Mono.just(CommonResult.success(graphService.getGraphTemplatePage(pageReqVO)));
    }

    /**
     * 获取全部工作流模板列表 (供对话选择)
     * @return 模板列表
     */
    @GetMapping("/list")
    public Mono<CommonResult<List<AiGraphTemplate>>> getGraphTemplateList() {
        return Mono.just(CommonResult.success(graphService.getGraphTemplateList()));
    }

    /**
     * 保存工作流的具体节点和边配置
     * @param saveReqVO 保存参数，包含节点、边和配置信息
     * @return 保存成功标识
     */
    @PostMapping("/save-detail")
    public Mono<CommonResult<Boolean>> saveGraphDetails(@Valid @RequestBody AiGraphDetailSaveReqVO saveReqVO) {
        graphService.saveGraphDetails(saveReqVO);
        return Mono.just(CommonResult.success(true));
    }

    /**
     * 获取工作流节点和边的具体配置详情
     * @param graphId 工作流 ID
     * @return 工作流配置详情，包含节点、边和参数
     */
    @GetMapping("/get-detail")
    public Mono<CommonResult<AiGraphDetailRespVO>> getGraphDetail(@RequestParam("graphId") Long graphId) {
        return Mono.just(CommonResult.success(graphService.getGraphDetail(graphId)));
    }

    /**
     * 分页查询工作流执行记录列表
     * @param pageReqVO 分页查询参数
     * @return 工作流执行分页数据
     */
    @GetMapping("/execution/page")
    public Mono<CommonResult<PageResult<AiGraphExecution>>> getExecutionPage(@Valid AiGraphExecutionPageReqVO pageReqVO) {
        return Mono.just(CommonResult.success(graphService.getExecutionPage(pageReqVO)));
    }

    /**
     * 获取指定工作流执行记录详情
     * @param id 执行记录 ID
     * @return 执行记录详情
     */
    @GetMapping("/execution/get")
    public Mono<CommonResult<AiGraphExecution>> getExecution(@RequestParam("id") Long id) {
        return Mono.just(CommonResult.success(graphService.getExecution(id)));
    }

    /**
     * 获取工作流执行的检查点列表
     * @param executionId 执行记录 ID
     * @return 检查点列表数据
     */
    @GetMapping("/execution/checkpoints")
    public Mono<CommonResult<List<AiGraphCheckpoint>>> getCheckpointList(@RequestParam("executionId") Long executionId) {
        return Mono.just(CommonResult.success(graphService.getCheckpointList(executionId)));
    }

    /**
     * 触发工作流执行
     * @param triggerReqVO 触发请求参数 (包含 graphId 与 initial inputs)
     * @return 运行实例 ID
     */
    @PostMapping("/execution/trigger")
    public Mono<CommonResult<Long>> triggerExecution(@Valid @RequestBody AiGraphExecutionTriggerReqVO triggerReqVO) {
        Long userId = 1L; // 默认管理员用户
        Long executionId = graphService.triggerExecution(triggerReqVO, userId);
        return Mono.just(CommonResult.success(executionId));
    }

    /**
     * 单步执行驱动工作流流转一次 (适合调试或人工唤醒)
     * @param executionId 运行实例 ID
     * @return 最新的运行实例状态
     */
    @PostMapping("/execution/step")
    public Mono<CommonResult<AiGraphExecution>> stepExecution(@RequestParam("executionId") Long executionId) {
        return Mono.just(CommonResult.success(graphService.stepExecution(executionId)));
    }
}

