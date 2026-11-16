package com.szb.agent.admin.controller.admin.vo.graph;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * 触发工作流执行 Request VO
 */
@Schema(description = "管理后台 - 触发工作流执行 Request VO")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiGraphExecutionTriggerReqVO {

    @Schema(description = "工作流模版 ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "工作流模版 ID 不能为空")
    private Long graphId;

    @Schema(description = "初始共享工作区输入变量 (如 query, params 等)", example = "{\"query\":\"生成年度研报\"}")
    private Map<String, Object> inputs;

    @Schema(description = "是否自动循环执行至终态或挂起 (默认 true)", example = "true")
    @Builder.Default
    private Boolean autoRun = true;
}
