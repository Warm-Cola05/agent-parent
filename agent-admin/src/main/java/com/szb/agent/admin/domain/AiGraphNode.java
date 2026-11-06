package com.szb.agent.admin.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.szb.agent.admin.common.pojo.BaseEntity;
import lombok.*;

/**
 * 工作流节点配置
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
@TableName("ai_graph_node")
public class AiGraphNode extends BaseEntity {

    /**
     * 节点 ID
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 所属工作流模版 ID
     */
    private Long graphId;

    /**
     * 节点业务唯一编码 (如 reader_node)
     */
    private String nodeCode;

    /**
     * 节点显示名称
     */
    private String name;

    /**
     * 节点类型: AGENT(智能体), CODE(Java物理代码), ROUTER(条件路由决策器)
     */
    private String type;

    /**
     * 绑定的角色 ID (当类型为 AGENT 时关联 ai_chat_role.id)
     */
    private Long roleId;

    /**
     * 节点私有变量配置 (JSON 格式)
     */
    private String configData;
}
