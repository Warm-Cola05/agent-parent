package com.szb.agent.admin.controller.admin.vo.graph;

import com.szb.agent.admin.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "管理后台 - 智能体工作流模版分页 Request VO")
public class AiGraphTemplatePageReqVO extends PageParam {

    @Schema(description = "工作流唯一识别编码", example = "contract")
    private String code;

    @Schema(description = "工作流名称", example = "联审")
    private String name;

    @Schema(description = "状态: 0正常, 1停用", example = "0")
    private Integer status;
}
