package com.szb.agent.admin.controller.admin;

import com.szb.agent.admin.common.pojo.CommonResult;
import com.szb.agent.admin.common.pojo.PageResult;
import com.szb.agent.admin.controller.admin.vo.knowledge.AiKnowledgePageReqVO;
import com.szb.agent.admin.controller.admin.vo.knowledge.AiKnowledgeSaveReqVO;
import com.szb.agent.admin.domain.AiKnowledge;
import com.szb.agent.admin.service.AiKnowledgeService;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

/**
 * 管理后台 - AI 知识库管理
 */
@RestController
@RequestMapping("/admin/knowledge")
public class AdminKnowledgeController {

    @Resource
    private AiKnowledgeService knowledgeService;

    /**
     * 创建 AI 知识库
     * @param createReqVO 创建参数
     * @return 新创建的知识库 ID
     */
    @PostMapping("/create")
    public Mono<CommonResult<Long>> createKnowledge(@Valid @RequestBody AiKnowledgeSaveReqVO createReqVO) {
        return Mono.just(CommonResult.success(knowledgeService.createKnowledge(createReqVO)));
    }

    /**
     * 更新 AI 知识库信息
     * @param updateReqVO 更新参数
     * @return 更新成功标识
     */
    @PutMapping("/update")
    public Mono<CommonResult<Boolean>> updateKnowledge(@Valid @RequestBody AiKnowledgeSaveReqVO updateReqVO) {
        knowledgeService.updateKnowledge(updateReqVO);
        return Mono.just(CommonResult.success(true));
    }

    /**
     * 删除指定的 AI 知识库
     * @param id 知识库 ID
     * @return 删除成功标识
     */
    @DeleteMapping("/delete")
    public Mono<CommonResult<Boolean>> deleteKnowledge(@RequestParam("id") Long id) {
        knowledgeService.deleteKnowledge(id);
        return Mono.just(CommonResult.success(true));
    }

    /**
     * 获取指定的 AI 知识库详情
     * @param id 知识库 ID
     * @return 知识库详情信息
     */
    @GetMapping("/get")
    public Mono<CommonResult<AiKnowledge>> getKnowledge(@RequestParam("id") Long id) {
        return Mono.just(CommonResult.success(knowledgeService.getKnowledge(id)));
    }

    /**
     * 分页查询 AI 知识库列表
     * @param pageReqVO 分页查询过滤参数
     * @return 分页列表数据
     */
    @GetMapping("/page")
    public Mono<CommonResult<PageResult<AiKnowledge>>> getKnowledgePage(@Valid AiKnowledgePageReqVO pageReqVO) {
        return Mono.just(CommonResult.success(knowledgeService.getKnowledgePage(pageReqVO)));
    }
}
