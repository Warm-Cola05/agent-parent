package com.szb.agent.admin.controller.admin;

import com.szb.agent.admin.common.enums.AiModelTypeEnum;
import com.szb.agent.admin.common.enums.AiPlatformEnum;
import com.szb.agent.admin.common.pojo.CommonResult;
import com.szb.agent.admin.common.pojo.PageResult;
import com.szb.agent.admin.controller.admin.vo.AiModelPageReqVO;
import com.szb.agent.admin.controller.admin.vo.AiModelSaveReqVO;
import com.szb.agent.admin.domain.AiModel;
import com.szb.agent.admin.service.AiModelService;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import lombok.Data;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

/**
 * 管理后台 - AI 模型管理
 */
@RestController
@RequestMapping("/admin/chat/model")
public class AdminModelController {

    @Resource
    private AiModelService modelService;

    /**
     * 创建 AI 模型
     * @param createReqVO 创建参数
     * @return 新创建的模型 ID
     */
    @PostMapping("/create")
    public Mono<CommonResult<Long>> createModel(@Valid @RequestBody AiModelSaveReqVO createReqVO) {
        return Mono.just(CommonResult.success(modelService.createModel(createReqVO)));
    }

    /**
     * 更新 AI 模型信息
     * @param updateReqVO 更新参数
     * @return 更新成功标识
     */
    @PutMapping("/update")
    public Mono<CommonResult<Boolean>> updateModel(@Valid @RequestBody AiModelSaveReqVO updateReqVO) {
        modelService.updateModel(updateReqVO);
        return Mono.just(CommonResult.success(true));
    }

    /**
     * 删除指定的 AI 模型
     * @param id 模型 ID
     * @return 删除成功标识
     */
    @DeleteMapping("/delete")
    public Mono<CommonResult<Boolean>> deleteModel(@RequestParam("id") Long id) {
        modelService.deleteModel(id);
        return Mono.just(CommonResult.success(true));
    }

    /**
     * 获取指定的 AI 模型详情
     * @param id 模型 ID
     * @return 模型详情信息
     */
    @GetMapping("/get")
    public Mono<CommonResult<AiModel>> getModel(@RequestParam("id") Long id) {
        return Mono.just(CommonResult.success(modelService.getModel(id)));
    }

    /**
     * 分页查询 AI 模型列表
     * @param pageReqVO 分页查询过滤参数
     * @return 分页列表数据
     */
    @GetMapping("/page")
    public Mono<CommonResult<PageResult<AiModel>>> getModelPage(@Valid AiModelPageReqVO pageReqVO) {
        return Mono.just(CommonResult.success(modelService.getModelPage(pageReqVO)));
    }

    /**
     * 获取支持的 AI 平台和模型类型的元数据列表
     * @return AI 平台和模型类型的映射数据列表
     */
    @GetMapping("/metadata")
    public Mono<CommonResult<ModelMetadataRespVO>> getModelMetadata() {
        java.util.List<java.util.Map<String, Object>> platforms = java.util.Arrays.stream(AiPlatformEnum.values())
                .map(p -> java.util.Map.<String, Object>of("platform", p.getPlatform(), "name", p.getName()))
                .collect(java.util.stream.Collectors.toList());

        java.util.List<java.util.Map<String, Object>> modelTypes = java.util.Arrays.stream(AiModelTypeEnum.values())
                .map(t -> java.util.Map.<String, Object>of("type", t.getType(), "name", t.getName()))
                .collect(java.util.stream.Collectors.toList());

        ModelMetadataRespVO resp = new ModelMetadataRespVO();
        resp.setPlatforms(platforms);
        resp.setModelTypes(modelTypes);
        return Mono.just(CommonResult.success(resp));
    }

    @Data
    public static class ModelMetadataRespVO {
        private java.util.List<java.util.Map<String, Object>> platforms;
        private java.util.List<java.util.Map<String, Object>> modelTypes;
    }
}
