package com.szb.agent.admin.controller.admin.vo.graph;

import com.szb.agent.admin.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "管理后台 - 智能体工作流执行实例分页 Request VO")
public class AiGraphExecutionPageReqVO extends PageParam {

    @Schema(description = "工作流模版 ID", example = "10")
    private Long graphId;

    @Schema(description = "状态: 0运行中, 1挂起, 2结束, 3失败", example = "0")
    private Integer status;

    @Schema(description = "运行会话唯一编码", example = "run_abc")
    private String code;
}
