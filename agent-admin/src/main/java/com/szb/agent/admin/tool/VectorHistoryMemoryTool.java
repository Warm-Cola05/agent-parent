package com.szb.agent.admin.tool;

import cn.hutool.core.collection.CollUtil;
import com.szb.agent.admin.common.enums.AiModelTypeEnum;
import com.szb.agent.admin.common.enums.CommonStatusEnum;
import com.szb.agent.admin.domain.AiModel;
import com.szb.agent.admin.service.AiModelService;
import com.szb.agent.admin.util.AiUtils;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.document.Document;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.Filter;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 长期历史记忆回溯工具（向量数据库版本）。
 * 采用 Qdrant 向量数据库检索较早前的对话记录。
 */
@Component
public class VectorHistoryMemoryTool implements BaseTool {

    @Resource
    @org.springframework.context.annotation.Lazy
    private AiModelService modelService;

    // 元数据映射类型，指定会话 ID 和用户 ID 为 String 级别数值以对齐 Qdrant
    private static final Map<String, Class<?>> METADATA_TYPES = Map.of(
            "conversationId", String.class,
            "userId", String.class
    );

    /**
     * 在以往聊天历史中进行基于语义相似度的向量检索。
     *
     * @param query 检索的查询词或语义概念，例如“悲伤的情绪”
     * @param toolContext Spring AI 注入的工具上下文，包含当前会话 ID
     * @return 查找到的历史对话记录段落
     */
    @Tool(name = "query_history_by_semantic",
          description = "在以往的聊天历史中进行语义相似度搜索。当用户问及很久以前讨论过的内容、或者上下文对话中不存在的历史事实，且通过普通关键字（LIKE）检索查不到时调用。参数 query 是要查询的历史语义意图。")
    public String queryHistoryBySemantic(String query, ToolContext toolContext) {
        if (toolContext == null || toolContext.getContext() == null) {
            return "【错误】无法获取 ToolContext，查询失败。";
        }

        Long conversationId = (Long) toolContext.getContext().get(AiUtils.TOOL_CONTEXT_CONVERSATION_ID);
        if (conversationId == null) {
            return "【错误】无法获取 CONVERSATION_ID，长期语义记忆查询失败。";
        }

        try {
            // 1. 获取启用的向量模型
            List<AiModel> models = modelService.getModelListByStatusAndType(
                    CommonStatusEnum.ENABLE.getStatus(),
                    AiModelTypeEnum.EMBEDDING.getType(),
                    null
            );
            if (CollUtil.isEmpty(models)) {
                return "【查询结果】未能在系统中找到处于启用状态的 Embedding 模型，语义记忆查询失败。";
            }
            Long embeddingModelId = models.get(0).getId();

            // 2. 获取 VectorStore 实例
            VectorStore vectorStore = modelService.getOrCreateVectorStore(embeddingModelId, METADATA_TYPES);
            if (vectorStore == null) {
                return "【查询结果】无法获取 VectorStore 实例，语义记忆查询失败。";
            }

            // 3. 构造过滤器，严格限制在当前会话的物理隔离沙箱内
            FilterExpressionBuilder b = new FilterExpressionBuilder();
            Filter.Expression filter = b.eq("conversationId", conversationId.toString()).build();

            // 4. 相似度向量搜索 Top 5 最相关的记忆片段
            List<Document> documents = vectorStore.similaritySearch(
                    SearchRequest.builder()
                            .query(query)
                            .topK(5)
                            .filterExpression(filter)
                            .build()
            );

            if (CollUtil.isEmpty(documents)) {
                return String.format("【查询结果】未能在语义存档中找到与 '%s' 相关的历史对话记录。", query);
            }

            String semanticLog = documents.stream()
                    .map(Document::getText)
                    .collect(Collectors.joining("\n---\n"));

            return "【已成功查询到相关的语义历史记忆记录】:\n" + semanticLog;
        } catch (Exception e) {
            return "【错误】执行向量检索异常: " + e.getMessage();
        }
    }
}
