package com.szb.agent.admin.controller.admin.vo.graph;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.util.List;

@Data
@Schema(description = "管理后台 - 智能体工作流画布详情 Response VO")
public class AiGraphDetailRespVO {

    @Schema(description = "工作流模版 ID", example = "10")
    private Long graphId;

    @Schema(description = "工作流唯一识别编码", example = "contract_audit_graph")
    private String code;

    @Schema(description = "工作流名称", example = "合同双智能体联审流")
    private String name;

    @Schema(description = "工作流描述说明", example = "一审分析+二审校验")
    private String description;

    @Schema(description = "状态: 0正常, 1停用", example = "0")
    private Integer status;

    @Schema(description = "节点配置列表")
    private List<AiGraphNodeVO> nodes;

    @Schema(description = "连线配置列表")
    private List<AiGraphEdgeVO> edges;
}
