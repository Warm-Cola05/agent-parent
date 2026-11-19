package com.szb.agent.admin.plan;

import com.szb.agent.admin.domain.plan.PlanTask;
import com.szb.agent.admin.domain.plan.ReflectionResult;
import com.szb.agent.admin.domain.plan.SingleAgentPlanState;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class AutonomousReActExecutorTest {

    @Test
    public void testSingleAgentPlanStateAndModels() {
        PlanTask task1 = PlanTask.builder()
                .step(1)
                .name("查询北京今日实时天气")
                .toolName("weather_query")
                .acceptanceCriteria("获取到气温与天气状况")
                .status("DONE")
                .summaryResult("北京今日晴朗 22°C，适宜看房")
                .build();

        PlanTask task2 = PlanTask.builder()
                .step(2)
                .name("计算 350 万房贷 30 年等额本息月供")
                .toolName("loan_interest_calculator")
                .acceptanceCriteria("获取到准确月供金额")
                .status("TODO")
                .build();

        SingleAgentPlanState state = SingleAgentPlanState.builder()
                .userGoal("查询北京看房天气并测算房贷")
                .memoryContext("用户偏好等额本息还款")
                .taskPool(new ArrayList<>(List.of(task1, task2)))
                .build();

        assertTrue(state.hasPendingTasks());
        String summary = state.buildCompletedFactsSummary();
        assertTrue(summary.contains("Step 1"));
        assertTrue(summary.contains("北京今日晴朗 22°C"));

        ReflectionResult reflection = ReflectionResult.builder()
                .passed(true)
                .keyTakeaway("首付30%月供为15521.85元")
                .reason("计算准确")
                .needReplan(true)
                .newRemainingTasks(List.of(
                        PlanTask.builder().step(3).name("重新测算首付40%(贷款300万)月供").status("TODO").build()
                ))
                .build();

        assertTrue(reflection.getPassed());
        assertTrue(reflection.getNeedReplan());
        assertEquals(1, reflection.getNewRemainingTasks().size());
    }
}
