package com.szb.agent.admin.controller.admin.vo.graph;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import java.util.List;

@Data
@Schema(description = "管理后台 - 智能体工作流画布详情保存 Request VO")
public class AiGraphDetailSaveReqVO {

    @Schema(description = "工作流模版 ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "10")
    @NotNull(message = "工作流模版ID不能为空")
    private Long graphId;

    @Schema(description = "节点配置列表")
    @Valid
    private List<AiGraphNodeVO> nodes;

    @Schema(description = "连线配置列表")
    @Valid
    private List<AiGraphEdgeVO> edges;
}
