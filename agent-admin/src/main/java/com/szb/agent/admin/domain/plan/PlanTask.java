package com.szb.agent.admin.domain.plan;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

/**
 * 单 Agent 规划子任务模型（承载要素一：任务分解 与 要素四：单步状态账本）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlanTask implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 步骤序号 (1, 2, 3...) */
    private Integer step;

    /** 子任务清晰具体的执行目标描述 */
    private String name;

    /** 依赖的前置步骤序号列表 (支持线性与 DAG 依赖表达) */
    private List<Integer> dependsOn;

    /** 预期调用的工具名称 (如 "weather_query", "loan_interest_calculator"，若纯推理则为 "NONE") */
    private String toolName;

    /** 该步骤的验收标准 (Acceptance Criteria，供 Reflector 对照审查) */
    private String acceptanceCriteria;

    /**
     * 任务状态流转枚举:
     * - TODO: 待执行
     * - RUNNING: 正在执行
     * - DONE: 执行成功并通过反思审查
     * - FAILED: 超过单步重试上限仍失败
     * - SKIPPED: 因动态重规划被修剪跳过
     */
    @Builder.Default
    private String status = "TODO";

    /** 工具或模型返回的原始输出 (Raw Observation，可能长达数千字) */
    private String rawResult;

    /** 经 Reflector 压缩提炼后的 150 字核心事实摘要 (Working Memory Compression，防上下文膨胀) */
    private String summaryResult;

    /** 反思审查评语 */
    private String reflection;

    /** 当前步骤已原地重试次数 (对应要素五：防单步死循环) */
    @Builder.Default
    private Integer retryCount = 0;
}
