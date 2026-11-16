package com.szb.agent.admin.controller.admin;

import com.szb.agent.admin.common.enums.AiDocumentSplitStrategyEnum;
import com.szb.agent.admin.common.pojo.CommonResult;
import com.szb.agent.admin.common.pojo.PageResult;
import com.szb.agent.admin.controller.admin.vo.knowledge.*;
import com.szb.agent.admin.domain.AiKnowledgeDocument;
import com.szb.agent.admin.service.AiKnowledgeDocumentService;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 管理后台 - AI 知识库文档管理
 */
@RestController
@RequestMapping("/admin/knowledge/document")
public class AdminKnowledgeDocumentController {

    @Resource
    private AiKnowledgeDocumentService knowledgeDocumentService;

    /**
     * 创建知识库文档
     * @param createReqVO 创建参数
     * @return 新创建的文档 ID
     */
    @PostMapping("/create")
    public Mono<CommonResult<Long>> createKnowledgeDocument(@Valid @RequestBody AiKnowledgeDocumentCreateReqVO createReqVO) {
        return Mono.just(CommonResult.success(knowledgeDocumentService.createKnowledgeDocument(createReqVO)));
    }

    /**
     * 批量创建知识库文档
     * @param createListReqVO 批量创建参数，包含多个文档的文件路径等信息
     * @return 新创建的所有文档 ID 列表
     */
    @PostMapping("/create-list")
    public Mono<CommonResult<List<Long>>> createKnowledgeDocumentList(@Valid @RequestBody AiKnowledgeDocumentCreateListReqVO createListReqVO) {
        return Mono.just(CommonResult.success(knowledgeDocumentService.createKnowledgeDocumentList(createListReqVO)));
    }

    /**
     * 更新知识库文档信息
     * @param updateReqVO 更新参数
     * @return 更新成功标识
     */
    @PutMapping("/update")
    public Mono<CommonResult<Boolean>> updateKnowledgeDocument(@Valid @RequestBody AiKnowledgeDocumentUpdateReqVO updateReqVO) {
        knowledgeDocumentService.updateKnowledgeDocument(updateReqVO);
        return Mono.just(CommonResult.success(true));
    }

    /**
     * 更新知识库文档的解析或启用状态
     * @param updateStatusReqVO 状态更新参数
     * @return 更新成功标识
     */
    @PutMapping("/update-status")
    public Mono<CommonResult<Boolean>> updateKnowledgeDocumentStatus(@Valid @RequestBody AiKnowledgeDocumentUpdateStatusReqVO updateStatusReqVO) {
        knowledgeDocumentService.updateKnowledgeDocumentStatus(updateStatusReqVO);
        return Mono.just(CommonResult.success(true));
    }

    /**
     * 删除指定的知识库文档
     * @param id 文档 ID
     * @return 删除成功标识
     */
    @DeleteMapping("/delete")
    public Mono<CommonResult<Boolean>> deleteKnowledgeDocument(@RequestParam("id") Long id) {
        knowledgeDocumentService.deleteKnowledgeDocument(id);
        return Mono.just(CommonResult.success(true));
    }

    /**
     * 获取指定的知识库文档详情
     * @param id 文档 ID
     * @return 文档详情
     */
    @GetMapping("/get")
    public Mono<CommonResult<AiKnowledgeDocument>> getKnowledgeDocument(@RequestParam("id") Long id) {
        return Mono.just(CommonResult.success(knowledgeDocumentService.getKnowledgeDocument(id)));
    }

    /**
     * 分页查询知识库文档列表
     * @param pageReqVO 分页查询过滤参数
     * @return 分页文档数据列表
     */
    @GetMapping("/page")
    public Mono<CommonResult<PageResult<AiKnowledgeDocument>>> getKnowledgeDocumentPage(@Valid AiKnowledgeDocumentPageReqVO pageReqVO) {
        return Mono.just(CommonResult.success(knowledgeDocumentService.getKnowledgeDocumentPage(pageReqVO)));
    }

    /**
     * 获取文档切片（分割）策略的选项列表
     * @return 切片策略 code 与 name 键值对列表
     */
    @GetMapping("/split-strategies")
    public Mono<CommonResult<List<Map<String, String>>>> getSplitStrategies() {
        List<Map<String, String>> list = Arrays.stream(AiDocumentSplitStrategyEnum.values())
                .map(strategy -> {
                    Map<String, String> map = new HashMap<>();
                    map.put("code", strategy.getCode());
                    map.put("name", strategy.getName());
                    return map;
                }).collect(Collectors.toList());
        return Mono.just(CommonResult.success(list));
    }
}
