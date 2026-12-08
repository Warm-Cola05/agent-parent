package com.szb.agent.admin.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.szb.agent.admin.common.pojo.BaseEntity;
import lombok.*;

/**
 * 智能体有环工作流模版
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
@TableName("ai_graph_template")
public class AiGraphTemplate extends BaseEntity {

    /**
     * 工作流模版 ID
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 工作流业务唯一编码 (如 contract_audit_graph)
     */
    private String code;

    /**
     * 工作流名称
     */
    private String name;

    /**
     * 工作流描述说明
     */
    private String description;

    /**
     * 状态: 0正常, 1停用
     */
    private Integer status;
}
