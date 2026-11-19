package com.szb.agent.admin.graph;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.szb.agent.admin.domain.*;
import com.szb.agent.admin.engine.AiGraphEngine;
import com.szb.agent.admin.mapper.*;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.lang.reflect.Proxy;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

public class AiGraphEngineTest {

    @Test
    public void testGraphEngineExecutionStepWithoutMockito() {
        AiGraphExecution execution = AiGraphExecution.builder()
                .id(1L)
                .code("EXEC_123")
                .graphId(100L)
                .userId(1L)
                .status(0)
                .currentNodeCode("START")
                .stateData("{\"query\":\"hello graph\"}")
                .build();

        List<AiGraphNode> nodes = List.of(
                AiGraphNode.builder().id(1L).graphId(100L).nodeCode("START").name("开始节点").type("CODE").build(),
                AiGraphNode.builder().id(2L).graphId(100L).nodeCode("worker_node").name("工作节点").type("CODE").build(),
                AiGraphNode.builder().id(3L).graphId(100L).nodeCode("END").name("结束节点").type("CODE").build()
        );

        List<AiGraphEdge> edges = List.of(
                AiGraphEdge.builder().id(1L).graphId(100L).fromNodeCode("START").toNodeCode("worker_node").conditionType("DEFAULT").build(),
                AiGraphEdge.builder().id(2L).graphId(100L).fromNodeCode("worker_node").toNodeCode("END").conditionType("DEFAULT").build()
        );

        List<AiGraphCheckpoint> savedCheckpoints = new ArrayList<>();
        AiGraphEngine engine = buildStubEngine(execution, nodes, edges, savedCheckpoints);

        AiGraphExecution result = engine.executeStep(1L);

        assertNotNull(result);
        assertEquals("END", result.getCurrentNodeCode());
        assertEquals(2, result.getStatus());
        assertEquals(1, savedCheckpoints.size());
        assertEquals("worker_node", savedCheckpoints.get(0).getNodeCode());
        assertTrue(savedCheckpoints.get(0).getStateSnapshot().contains("worker_node_output"));
    }

    @Test
    public void testTriggerGraphExecution_AutoRunAndSpelBranching() {
        AiGraphExecution execution = AiGraphExecution.builder()
                .id(2L)
                .code("EXEC_SPEL_85")
                .graphId(200L)
                .userId(1L)
                .status(0)
                .currentNodeCode("START")
                .stateData("{\"goal\":\"编写快速排序代码\",\"score\":85}")
                .build();

        List<AiGraphNode> nodes = List.of(
                AiGraphNode.builder().id(1L).graphId(200L).nodeCode("node_router").name("评审路由节点").type("ROUTER").build(),
                AiGraphNode.builder().id(2L).graphId(200L).nodeCode("node_pass").name("通过归档节点").type("CODE")
                        .configData("{\"outputKey\":\"passResult\"}").build(),
                AiGraphNode.builder().id(3L).graphId(200L).nodeCode("node_rewrite").name("退回重写节点").type("CODE").build()
        );

        List<AiGraphEdge> edges = List.of(
                AiGraphEdge.builder().id(1L).graphId(200L).fromNodeCode("START").toNodeCode("node_router").conditionType("DEFAULT").build(),
                AiGraphEdge.builder().id(2L).graphId(200L).fromNodeCode("node_router").toNodeCode("node_pass")
                        .conditionType("CONDITIONAL").conditionExpression("#score >= 80").build(),
                AiGraphEdge.builder().id(3L).graphId(200L).fromNodeCode("node_router").toNodeCode("node_rewrite")
                        .conditionType("CONDITIONAL").conditionExpression("#score < 80").build(),
                AiGraphEdge.builder().id(4L).graphId(200L).fromNodeCode("node_pass").toNodeCode("END").conditionType("DEFAULT").build()
        );

        List<AiGraphCheckpoint> savedCheckpoints = new ArrayList<>();
        AiGraphEngine engine = buildStubEngine(execution, nodes, edges, savedCheckpoints);

        AiGraphExecution finalExec = engine.runUntilEndOrPause(2L, 20);

        assertEquals(2, finalExec.getStatus()); // 2 = COMPLETED
        assertEquals("END", finalExec.getCurrentNodeCode());
        assertEquals(2, savedCheckpoints.size());
        assertEquals("node_router", savedCheckpoints.get(0).getNodeCode());
        assertEquals("node_pass", savedCheckpoints.get(1).getNodeCode());
        assertTrue(finalExec.getStateData().contains("passResult"));
    }

    @Test
    public void testStepByStepAndHumanInTheLoopPause() {
        AiGraphExecution execution = AiGraphExecution.builder()
                .id(3L)
                .code("EXEC_HITL")
                .graphId(300L)
                .userId(1L)
                .status(0)
                .currentNodeCode("START")
                .stateData("{\"amount\":50000}")
                .build();

        List<AiGraphNode> nodes = List.of(
                AiGraphNode.builder().id(1L).graphId(300L).nodeCode("node_audit").name("高危大额退款审计节点").type("CODE")
                        .configData("{\"pauseForHuman\":true,\"outputKey\":\"auditReady\"}").build(),
                AiGraphNode.builder().id(2L).graphId(300L).nodeCode("node_transfer").name("执行转账节点").type("CODE")
                        .configData("{\"outputKey\":\"transferDone\"}").build()
        );

        List<AiGraphEdge> edges = List.of(
                AiGraphEdge.builder().id(1L).graphId(300L).fromNodeCode("START").toNodeCode("node_audit").conditionType("DEFAULT").build(),
                AiGraphEdge.builder().id(2L).graphId(300L).fromNodeCode("node_audit").toNodeCode("node_transfer").conditionType("DEFAULT").build(),
                AiGraphEdge.builder().id(3L).graphId(300L).fromNodeCode("node_transfer").toNodeCode("END").conditionType("DEFAULT").build()
        );

        List<AiGraphCheckpoint> savedCheckpoints = new ArrayList<>();
        AiGraphEngine engine = buildStubEngine(execution, nodes, edges, savedCheckpoints);

        // 1. 自动运行：在 node_audit 执行完后遇到 pauseForHuman=true，自动挂起为 status=1 (WAITING_INPUT)
        AiGraphExecution pausedExec = engine.runUntilEndOrPause(3L, 20);
        assertEquals(1, pausedExec.getStatus());
        assertEquals("node_transfer", pausedExec.getCurrentNodeCode());
        assertEquals(1, savedCheckpoints.size());

        // 2. 人工审批通过后，调用 executeStep 唤醒恢复执行 node_transfer 直至 END (status=2)
        AiGraphExecution resumedExec = engine.executeStep(3L);
        assertEquals(2, resumedExec.getStatus());
        assertEquals("END", resumedExec.getCurrentNodeCode());
        assertEquals(2, savedCheckpoints.size());
        assertTrue(resumedExec.getStateData().contains("transferDone"));
    }

    private AiGraphEngine buildStubEngine(AiGraphExecution execution,
                                          List<AiGraphNode> nodes,
                                          List<AiGraphEdge> edges,
                                          List<AiGraphCheckpoint> savedCheckpoints) {
        AiGraphExecutionMapper executionMapper = (AiGraphExecutionMapper) Proxy.newProxyInstance(
                AiGraphExecutionMapper.class.getClassLoader(),
                new Class[]{AiGraphExecutionMapper.class},
                (proxy, method, args) -> {
                    if ("selectById".equals(method.getName())) {
                        return execution;
                    }
                    if ("updateById".equals(method.getName())) {
                        return 1;
                    }
                    return null;
                }
        );

        AiGraphCheckpointMapper checkpointMapper = (AiGraphCheckpointMapper) Proxy.newProxyInstance(
                AiGraphCheckpointMapper.class.getClassLoader(),
                new Class[]{AiGraphCheckpointMapper.class},
                (proxy, method, args) -> {
                    if ("insert".equals(method.getName())) {
                        savedCheckpoints.add((AiGraphCheckpoint) args[0]);
                        return 1;
                    }
                    return null;
                }
        );

        AiGraphNodeMapper nodeMapper = (AiGraphNodeMapper) Proxy.newProxyInstance(
                AiGraphNodeMapper.class.getClassLoader(),
                new Class[]{AiGraphNodeMapper.class},
                (proxy, method, args) -> {
                    if ("selectListByGraphId".equals(method.getName())) {
                        return nodes;
                    }
                    return Collections.emptyList();
                }
        );

        AiGraphEdgeMapper edgeMapper = (AiGraphEdgeMapper) Proxy.newProxyInstance(
                AiGraphEdgeMapper.class.getClassLoader(),
                new Class[]{AiGraphEdgeMapper.class},
                (proxy, method, args) -> {
                    if ("selectListByGraphId".equals(method.getName())) {
                        return edges;
                    }
                    return Collections.emptyList();
                }
        );

        AiChatRoleMapper chatRoleMapper = (AiChatRoleMapper) Proxy.newProxyInstance(
                AiChatRoleMapper.class.getClassLoader(),
                new Class[]{AiChatRoleMapper.class},
                (proxy, method, args) -> null
        );

        AiGraphEngine engine = new AiGraphEngine();
        ReflectionTestUtils.setField(engine, "executionMapper", executionMapper);
        ReflectionTestUtils.setField(engine, "checkpointMapper", checkpointMapper);
        ReflectionTestUtils.setField(engine, "nodeMapper", nodeMapper);
        ReflectionTestUtils.setField(engine, "edgeMapper", edgeMapper);
        ReflectionTestUtils.setField(engine, "chatRoleMapper", chatRoleMapper);
        ReflectionTestUtils.setField(engine, "chatModel", Optional.empty());
        ReflectionTestUtils.setField(engine, "objectMapper", new ObjectMapper());
        return engine;
    }
}
