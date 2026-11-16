package com.szb.agent.admin.controller.admin.vo.graph;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

@Data
@Schema(description = "管理后台 - 工作流节点配置 DTO")
public class AiGraphNodeVO {

    @Schema(description = "节点业务唯一编码 (如 reader_node)", requiredMode = Schema.RequiredMode.REQUIRED, example = "reader_node")
    @NotEmpty(message = "节点业务编码不能为空")
    private String nodeCode;

    @Schema(description = "节点显示名称", requiredMode = Schema.RequiredMode.REQUIRED, example = "解析智能体")
    @NotEmpty(message = "节点名称不能为空")
    private String name;

    @Schema(description = "节点类型: AGENT(智能体), CODE(Java物理代码), ROUTER(条件路由决策器)", requiredMode = Schema.RequiredMode.REQUIRED, example = "AGENT")
    @NotEmpty(message = "节点类型不能为空")
    private String type;

    @Schema(description = "绑定的角色 ID (当类型为 AGENT 时关联 ai_chat_role.id)", example = "1")
    private Long roleId;

    @Schema(description = "节点私有变量配置 (JSON 格式)", example = "{\"timeout\":30}")
    private String configData;
}
