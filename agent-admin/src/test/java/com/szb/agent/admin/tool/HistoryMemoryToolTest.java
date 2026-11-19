package com.szb.agent.admin.tool;

import cn.hutool.core.collection.CollUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.szb.agent.admin.common.enums.AiModelTypeEnum;
import com.szb.agent.admin.common.enums.CommonStatusEnum;
import com.szb.agent.admin.domain.AiChatMessage;
import com.szb.agent.admin.domain.AiModel;
import com.szb.agent.admin.mapper.AiChatMessageMapper;
import com.szb.agent.admin.service.AiModelService;
import com.szb.agent.admin.util.AiUtils;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;

import com.szb.agent.admin.service.impl.AiVectorMemoryServiceImpl;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class HistoryMemoryToolTest {

    @Mock
    private AiChatMessageMapper chatMessageMapper;

    @Mock
    private AiModelService modelService;

    @InjectMocks
    private DbHistoryMemoryTool dbHistoryMemoryTool;

    @InjectMocks
    private VectorHistoryMemoryTool vectorHistoryMemoryTool;

    @InjectMocks
    private AiVectorMemoryServiceImpl aiVectorMemoryService;

    @Test
    public void testDbHistoryMemoryTool_NullContext() {
        String result = dbHistoryMemoryTool.queryHistoricalConversations("test", null);
        assertTrue(result.contains("无法获取 ToolContext"));
    }

    @Test
    public void testDbHistoryMemoryTool_MissingConversationId() {
        ToolContext toolContext = new ToolContext(new HashMap<>());
        String result = dbHistoryMemoryTool.queryHistoricalConversations("test", toolContext);
        assertTrue(result.contains("无法在 ToolContext 中获取 CONVERSATION_ID"));
    }

    @Test
    public void testDbHistoryMemoryTool_NoMessages() {
        Map<String, Object> context = new HashMap<>();
        context.put(AiUtils.TOOL_CONTEXT_CONVERSATION_ID, 123L);
        ToolContext toolContext = new ToolContext(context);

        when(chatMessageMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(Collections.emptyList());

        String result = dbHistoryMemoryTool.queryHistoricalConversations("test", toolContext);
        assertTrue(result.contains("未能在长期存档中找到与 'test' 相关的历史消息记录"));
    }

    @Test
    public void testDbHistoryMemoryTool_Success() {
        Map<String, Object> context = new HashMap<>();
        context.put(AiUtils.TOOL_CONTEXT_CONVERSATION_ID, 123L);
        ToolContext toolContext = new ToolContext(context);

        List<AiChatMessage> messages = new ArrayList<>();
        messages.add(new AiChatMessage().setId(2L).setConversationId(123L).setType("assistant").setContent("World"));
        messages.add(new AiChatMessage().setId(1L).setConversationId(123L).setType("user").setContent("Hello"));

        when(chatMessageMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(messages);

        String result = dbHistoryMemoryTool.queryHistoricalConversations("Hello", toolContext);
        assertTrue(result.contains("已成功查询到相关的长期历史对话记录"));
        // Assert chronological order (after reverse): Hello (id:1) then World (id:2)
        assertTrue(result.indexOf("用户") < result.indexOf("助手"));
        assertTrue(result.contains("[用户]: Hello"));
        assertTrue(result.contains("[助手]: World"));
    }

    @Test
    public void testVectorHistoryMemoryTool_NullContext() {
        String result = vectorHistoryMemoryTool.queryHistoryBySemantic("test", null);
        assertTrue(result.contains("无法获取 ToolContext"));
    }

    @Test
    public void testVectorHistoryMemoryTool_MissingConversationId() {
        ToolContext toolContext = new ToolContext(new HashMap<>());
        String result = vectorHistoryMemoryTool.queryHistoryBySemantic("test", toolContext);
        assertTrue(result.contains("无法获取 CONVERSATION_ID"));
    }

    @Test
    public void testVectorHistoryMemoryTool_NoEnabledModels() {
        Map<String, Object> context = new HashMap<>();
        context.put(AiUtils.TOOL_CONTEXT_CONVERSATION_ID, 123L);
        ToolContext toolContext = new ToolContext(context);

        when(modelService.getModelListByStatusAndType(
                eq(CommonStatusEnum.ENABLE.getStatus()),
                eq(AiModelTypeEnum.EMBEDDING.getType()),
                isNull()
        )).thenReturn(Collections.emptyList());

        String result = vectorHistoryMemoryTool.queryHistoryBySemantic("test", toolContext);
        assertTrue(result.contains("未能在系统中找到处于启用状态的 Embedding 模型"));
    }

    @Test
    public void testVectorHistoryMemoryTool_NoVectorStore() {
        Map<String, Object> context = new HashMap<>();
        context.put(AiUtils.TOOL_CONTEXT_CONVERSATION_ID, 123L);
        ToolContext toolContext = new ToolContext(context);

        List<AiModel> models = List.of(new AiModel().setId(1L).setName("text-embedding-v1"));
        when(modelService.getModelListByStatusAndType(
                eq(CommonStatusEnum.ENABLE.getStatus()),
                eq(AiModelTypeEnum.EMBEDDING.getType()),
                isNull()
        )).thenReturn(models);

        when(modelService.getOrCreateVectorStore(eq(1L), any())).thenReturn(null);

        String result = vectorHistoryMemoryTool.queryHistoryBySemantic("test", toolContext);
        assertTrue(result.contains("无法获取 VectorStore 实例"));
    }

    @Test
    public void testVectorHistoryMemoryTool_Success() {
        Map<String, Object> context = new HashMap<>();
        context.put(AiUtils.TOOL_CONTEXT_CONVERSATION_ID, 123L);
        ToolContext toolContext = new ToolContext(context);

        List<AiModel> models = List.of(new AiModel().setId(1L).setName("text-embedding-v1"));
        when(modelService.getModelListByStatusAndType(
                eq(CommonStatusEnum.ENABLE.getStatus()),
                eq(AiModelTypeEnum.EMBEDDING.getType()),
                isNull()
        )).thenReturn(models);

        VectorStore vectorStore = mock(VectorStore.class);
        when(modelService.getOrCreateVectorStore(eq(1L), any())).thenReturn(vectorStore);

        List<Document> docs = List.of(
                new Document("User: Hello\nAssistant: World", Map.of("conversationId", "123"))
        );
        when(vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(docs);

        String result = vectorHistoryMemoryTool.queryHistoryBySemantic("test", toolContext);
        assertTrue(result.contains("已成功查询到相关的语义历史记忆记录"));
        assertTrue(result.contains("User: Hello\nAssistant: World"));
    }

    @Test
    public void testAiVectorMemoryService_Success() {
        AiChatMessage userMsg = new AiChatMessage();
        userMsg.setConversationId(123L);
        userMsg.setUserId(456L);
        userMsg.setContent("User question");

        AiChatMessage assistantMsg = new AiChatMessage();
        assistantMsg.setContent("Assistant answer");

        List<AiModel> models = List.of(new AiModel().setId(1L).setName("text-embedding-v1"));
        when(modelService.getModelListByStatusAndType(
                eq(CommonStatusEnum.ENABLE.getStatus()),
                eq(AiModelTypeEnum.EMBEDDING.getType()),
                isNull()
        )).thenReturn(models);

        VectorStore vectorStore = mock(VectorStore.class);
        when(modelService.getOrCreateVectorStore(eq(1L), any())).thenReturn(vectorStore);

        aiVectorMemoryService.asyncVectorizeChatPair(userMsg, assistantMsg);

        verify(vectorStore, times(1)).add(anyList());
    }
}
