package com.szb.agent.admin.controller.admin;

import com.szb.agent.admin.common.enums.CommonStatusEnum;
import com.szb.agent.admin.common.pojo.CommonResult;
import com.szb.agent.admin.common.pojo.PageResult;
import com.szb.agent.admin.controller.admin.vo.skill.AiSkillPageReqVO;
import com.szb.agent.admin.controller.admin.vo.skill.AiSkillSaveReqVO;
import com.szb.agent.admin.domain.AiSkill;
import com.szb.agent.admin.service.AiSkillService;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * 管理后台 - AI 动态技能管理
 */
@RestController
@RequestMapping("/admin/chat/skill")
public class AdminSkillController {

    @Resource
    private AiSkillService skillService;

    /**
     * 创建 AI 动态技能
     *
     * @param createReqVO 创建参数
     * @return 新创建的技能 ID
     */
    @PostMapping("/create")
    public Mono<CommonResult<Long>> createSkill(@Valid @RequestBody AiSkillSaveReqVO createReqVO) {
        return Mono.just(CommonResult.success(skillService.createSkill(createReqVO)));
    }

    /**
     * 更新 AI 动态技能信息
     *
     * @param updateReqVO 更新参数
     * @return 更新成功标识
     */
    @PutMapping("/update")
    public Mono<CommonResult<Boolean>> updateSkill(@Valid @RequestBody AiSkillSaveReqVO updateReqVO) {
        skillService.updateSkill(updateReqVO);
        return Mono.just(CommonResult.success(true));
    }

    /**
     * 删除指定的 AI 动态技能
     *
     * @param id 技能 ID
     * @return 删除成功标识
     */
    @DeleteMapping("/delete")
    public Mono<CommonResult<Boolean>> deleteSkill(@RequestParam("id") Long id) {
        skillService.deleteSkill(id);
        return Mono.just(CommonResult.success(true));
    }

    /**
     * 获取指定的 AI 动态技能详情
     *
     * @param id 技能 ID
     * @return 技能详情信息
     */
    @GetMapping("/get")
    public Mono<CommonResult<AiSkill>> getSkill(@RequestParam("id") Long id) {
        return Mono.just(CommonResult.success(skillService.getSkill(id)));
    }

    /**
     * 分页查询 AI 动态技能列表
     *
     * @param pageReqVO 分页查询过滤参数
     * @return 分页列表数据
     */
    @GetMapping("/page")
    public Mono<CommonResult<PageResult<AiSkill>>> getSkillPage(@Valid AiSkillPageReqVO pageReqVO) {
        return Mono.just(CommonResult.success(skillService.getSkillPage(pageReqVO)));
    }

    /**
     * 获取所有启用的 AI 动态技能列表（供角色绑定选择）
     *
     * @return 启用的技能列表
     */
    @GetMapping("/list")
    public Mono<CommonResult<List<AiSkill>>> getSkillList() {
        return Mono.just(CommonResult.success(skillService.getSkillListByStatus(CommonStatusEnum.ENABLE.getStatus())));
    }

    /**
     * 调试/测试运行指定的 AI 动态技能
     *
     * @param id        技能 ID
     * @param arguments 入参 JSON 字符串
     * @return 脚本运行结果
     */
    @PostMapping("/execute")
    public Mono<CommonResult<String>> executeSkill(@RequestParam("id") Long id,
                                                   @RequestBody(required = false) String arguments) {
        return Mono.just(CommonResult.success(skillService.executeSkill(id, arguments)));
    }

    /**
     * 从 SKILL.md 文本内容一键解析并导入/更新技能
     *
     * @param markdownContent SKILL.md 格式的 Markdown 文本
     * @return 导入或更新后的技能 ID
     */
    @PostMapping("/import-markdown")
    public Mono<CommonResult<Long>> importSkillFromMarkdown(@RequestBody String markdownContent) {
        return Mono.just(CommonResult.success(skillService.importSkillFromMarkdown(markdownContent)));
    }

    /**
     * 上传并从 Zip 压缩包导入/更新多文件技能包 (包含 SKILL.md, scripts/, references/)
     *
     * @param filePart Zip 文件流
     * @return 导入或更新后的技能 ID
     */
    @PostMapping(value = "/import-zip", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    public Mono<CommonResult<Long>> importSkillFromZip(@RequestPart("file") org.springframework.http.codec.multipart.FilePart filePart) {
        return org.springframework.core.io.buffer.DataBufferUtils.join(filePart.content())
                .map(dataBuffer -> {
                    try {
                        byte[] bytes = new byte[dataBuffer.readableByteCount()];
                        dataBuffer.read(bytes);
                        return CommonResult.success(skillService.importSkillFromZip(new java.io.ByteArrayInputStream(bytes)));
                    } finally {
                        org.springframework.core.io.buffer.DataBufferUtils.release(dataBuffer);
                    }
                });
    }

}

