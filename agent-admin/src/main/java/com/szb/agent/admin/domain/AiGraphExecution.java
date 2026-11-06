package com.szb.agent.admin.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.szb.agent.admin.common.pojo.BaseEntity;
import lombok.*;

/**
 * 工作流运行实例 (存储当前有环图会话的最新 State 数据)
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
@TableName("ai_graph_execution")
public class AiGraphExecution extends BaseEntity {

    /**
     * 运行实例 ID
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 运行会话唯一业务编码
     */
    private String code;

    /**
     * 工作流模版 ID
     */
    private Long graphId;

    /**
     * 发起用户 ID
     */
    private Long userId;

    /**
     * 状态: 0运行中, 1等待人工审批(挂起), 2成功结束, 3执行失败
     */
    private Integer status;

    /**
     * 当前正停留在哪一个节点
     */
    private String currentNodeCode;

    /**
     * 序列化后的全局状态上下文数据 (JSON 格式，保存实时运行数据)
     */
    private String stateData;
}
