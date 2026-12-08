package com.szb.agent.admin.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.szb.agent.admin.common.pojo.BaseEntity;
import lombok.*;

/**
 * 工作流连线/路由配置
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
@TableName("ai_graph_edge")
public class AiGraphEdge extends BaseEntity {

    /**
     * 连线 ID
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 所属工作流模版 ID
     */
    private Long graphId;

    /**
     * 起始节点 Code
     */
    private String fromNodeCode;

    /**
     * 目标节点 Code
     */
    private String toNodeCode;

    /**
     * 过渡条件类型: DEFAULT(直接跳转), CONDITIONAL(条件分支路由)
     */
    private String conditionType;

    /**
     * 条件路由判定表达式 (支持 SpEL)
     */
    private String conditionExpression;
}
