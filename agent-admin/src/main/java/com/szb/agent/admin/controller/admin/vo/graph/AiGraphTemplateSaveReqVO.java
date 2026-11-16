package com.szb.agent.admin.controller.admin.vo.graph;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
@Schema(description = "管理后台 - 智能体工作流模版新增/修改 Request VO")
public class AiGraphTemplateSaveReqVO {

    @Schema(description = "工作流模版 ID", example = "10")
    private Long id;

    @Schema(description = "工作流唯一识别编码", requiredMode = Schema.RequiredMode.REQUIRED, example = "contract_audit_graph")
    @NotEmpty(message = "工作流识别编码不能为空")
    private String code;

    @Schema(description = "工作流名称", requiredMode = Schema.RequiredMode.REQUIRED, example = "合同双智能体联审流")
    @NotEmpty(message = "工作流名称不能为空")
    private String name;

    @Schema(description = "工作流描述说明", example = "一审分析+二审校验")
    private String description;

    @Schema(description = "状态: 0正常, 1停用", requiredMode = Schema.RequiredMode.REQUIRED, example = "0")
    @NotNull(message = "状态不能为空")
    private Integer status;
}
