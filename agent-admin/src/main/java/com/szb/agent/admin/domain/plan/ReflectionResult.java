package com.szb.agent.admin.domain.plan;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

/**
 * 自我反思与动态重规划评估结果模型（承载要素三：Reflection & Re-planning）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReflectionResult implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 1. 有效性审查：当前步骤执行结果是否满足 acceptanceCriteria */
    private Boolean passed;

    /** 2. 记忆压缩：提炼出 150 字以内的核心事实结论 (Key Takeaway)，供后续步骤引用 */
    private String keyTakeaway;

    /** 3. 审查简评 (用于向前端 SSE 实时展示反思过程) */
    private String reason;

    /** 4. 完备性审查：当前已收集的事实是否已提前 100% 满足用户全局目标 (支持 Early Stop) */
    @Builder.Default
    private Boolean goalAchievedEarly = false;

    /** 5. 假设一致性审查：本步新发现是否推翻了后续计划，需要触发动态重规划 (Re-planning) */
    @Builder.Default
    private Boolean needReplan = false;

    /** 当 needReplan = true 时，由模型重新生成的后续替代子任务列表 */
    private List<PlanTask> newRemainingTasks;
}
