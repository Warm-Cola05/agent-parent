package com.szb.agent.admin.domain.plan;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 单 Agent 全局规划状态账本（承载要素四：状态记忆协同 与 要素五：安全熔断边界）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SingleAgentPlanState implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 用户的初始宏观目标 */
    private String userGoal;

    /** 融合了短期 Redis 记忆与长期 Qdrant 记忆的上下文背景 */
    private String memoryContext;

    /** 动态维护的子任务池 */
    @Builder.Default
    private List<PlanTask> taskPool = new ArrayList<>();

    /** 当前已执行的全局循环步数 */
    @Builder.Default
    private Integer currentIteration = 0;

    /** 全局硬性最大迭代步数阈值 (默认 8 步，防死循环烧 Token) */
    @Builder.Default
    private Integer maxIterations = 8;

    /** 判断队列中是否还有待办子任务 */
    public boolean hasPendingTasks() {
        return taskPool != null && taskPool.stream().anyMatch(t -> "TODO".equalsIgnoreCase(t.getStatus()));
    }

    /** 提取所有已完成步骤的高密度事实摘要（作为下一步的精简上下文） */
    public String buildCompletedFactsSummary() {
        if (taskPool == null) {
            return "";
        }
        return taskPool.stream()
                .filter(t -> "DONE".equalsIgnoreCase(t.getStatus()) || "FAILED".equalsIgnoreCase(t.getStatus()))
                .map(t -> String.format("- [Step %d: %s] (%s) ➔ 核心结论：%s",
                        t.getStep(), t.getName(), t.getStatus(), t.getSummaryResult()))
                .collect(Collectors.joining("\n"));
    }
}
