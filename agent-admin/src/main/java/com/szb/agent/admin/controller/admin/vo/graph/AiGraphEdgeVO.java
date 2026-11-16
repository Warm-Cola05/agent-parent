package com.szb.agent.admin.controller.admin.vo.graph;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

@Data
@Schema(description = "管理后台 - 工作流连线/路由配置 DTO")
public class AiGraphEdgeVO {

    @Schema(description = "起始节点 Code", requiredMode = Schema.RequiredMode.REQUIRED, example = "reader_node")
    @NotEmpty(message = "起始节点编码不能为空")
    private String fromNodeCode;

    @Schema(description = "目标节点 Code", requiredMode = Schema.RequiredMode.REQUIRED, example = "writer_node")
    @NotEmpty(message = "目标节点编码不能为空")
    private String toNodeCode;

    @Schema(description = "过渡条件类型: DEFAULT(直接跳转), CONDITIONAL(条件分支路由)", requiredMode = Schema.RequiredMode.REQUIRED, example = "DEFAULT")
    @NotEmpty(message = "过渡条件类型不能为空")
    private String conditionType;

    @Schema(description = "条件路由判定表达式 (支持 SpEL)", example = "#state.riskCount > 0")
    private String conditionExpression;
}
