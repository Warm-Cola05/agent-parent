package com.szb.agent.admin.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.szb.agent.admin.common.enums.AiModelTypeEnum;
import com.szb.agent.admin.common.enums.CommonStatusEnum;
import com.szb.agent.admin.domain.AiChatMessage;
import com.szb.agent.admin.domain.AiModel;
import com.szb.agent.admin.domain.AiSkill;
import com.szb.agent.admin.service.AiModelService;
import com.szb.agent.admin.service.AiVectorMemoryService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.Filter;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Service
@Slf4j
public class AiVectorMemoryServiceImpl implements AiVectorMemoryService {

    @Resource
    private AiModelService modelService;

    // 元数据映射类型，指定会话 ID 和用户 ID 为 String 级别数值以适配 Qdrant
    private static final Map<String, Class<?>> CHAT_METADATA_TYPES = Map.of(
            "conversationId", String.class,
            "userId", String.class,
            "msgType", String.class
    );

    private static final Map<String, Class<?>> SKILL_METADATA_TYPES = Map.of(
            "skillId", String.class,
            "msgType", String.class
    );

    @Override
    @Async
    public void asyncVectorizeChatPair(AiChatMessage userMsg, AiChatMessage assistantMsg) {
        try {
            // 1. 获取启用的向量化嵌入模型
            List<AiModel> models = modelService.getModelListByStatusAndType(
                    CommonStatusEnum.ENABLE.getStatus(),
                    AiModelTypeEnum.EMBEDDING.getType(),
                    null
            );
            if (CollUtil.isEmpty(models)) {
                log.warn("[向量记忆] 未能在系统中找到处于启用状态的 Embedding 模型，取消本次向量写入。");
                return;
            }
            Long embeddingModelId = models.get(0).getId();

            // 2. 解析出对应 Qdrant 向量库实例
            VectorStore vectorStore = modelService.getOrCreateVectorStore(embeddingModelId, CHAT_METADATA_TYPES);
            if (vectorStore == null) {
                log.warn("[向量记忆] 无法创建或获取 VectorStore 实例，取消本次向量写入。");
                return;
            }

            // 3. 构建语义段落与元数据隔离标签
            String chunkText = String.format("【历史对话记录】\n用户问题: %s\n助手回复: %s", 
                    userMsg.getContent(), assistantMsg.getContent());

            Document document = new Document(chunkText);
            document.getMetadata().put("conversationId", userMsg.getConversationId().toString());
            document.getMetadata().put("userId", userMsg.getUserId().toString());
            document.getMetadata().put("msgType", "historical_history");

            // 4. 执行写入
            vectorStore.add(List.of(document));
            log.info("[向量记忆] 成功为会话: {} 异步向量化并存入 Qdrant 记忆数据库", userMsg.getConversationId());
        } catch (Exception e) {
            log.error("[向量记忆] 异步写入 Qdrant 发生异常", e);
        }
    }

    public static String getSkillDocumentId(Long skillId) {
        return UUID.nameUUIDFromBytes(("ai_skill_" + skillId).getBytes(StandardCharsets.UTF_8)).toString();
    }

    @Override
    @Async
    public void asyncVectorizeSkill(AiSkill skill) {
        if (skill == null || skill.getId() == null) {
            return;
        }
        // 若技能已被禁用，则直接从向量库中移除该技能向量，避免 Skill RAG 错误召回
        if (skill.getStatus() != null && CommonStatusEnum.DISABLE.getStatus().equals(skill.getStatus())) {
            asyncDeleteSkillVector(skill.getId());
            return;
        }
        try {
            List<AiModel> models = modelService.getModelListByStatusAndType(
                    CommonStatusEnum.ENABLE.getStatus(),
                    AiModelTypeEnum.EMBEDDING.getType(),
                    null
            );
            if (CollUtil.isEmpty(models)) {
                log.warn("[Skill RAG] 未能在系统中找到处于启用状态的 Embedding 模型，跳过技能向量写入。");
                return;
            }
            Long embeddingModelId = models.get(0).getId();
            VectorStore vectorStore = modelService.getOrCreateVectorStore(embeddingModelId, SKILL_METADATA_TYPES);
            if (vectorStore == null) {
                log.warn("[Skill RAG] 无法创建或获取 VectorStore 实例，跳过技能向量写入。");
                return;
            }

            String chunkText = String.format("【技能编码】%s\n【显示名称】%s\n【功能描述】%s",
                    skill.getName(),
                    StrUtil.nullToDefault(skill.getDisplayName(), ""),
                    StrUtil.nullToDefault(skill.getDescription(), ""));

            String docId = getSkillDocumentId(skill.getId());
            Map<String, Object> metadata = new HashMap<>();
            metadata.put("skillId", skill.getId().toString());
            metadata.put("msgType", "skill_vector");

            Document document = new Document(docId, chunkText, metadata);

            // Qdrant 在收到相同 Point ID (UUID) 的数据时，会自动执行 Upsert 覆盖更新现有向量与元数据
            vectorStore.add(List.of(document));
            log.info("[Skill RAG] 成功为技能 id={}, name={} 异步更新/写入 Qdrant 向量索引, docId={}", skill.getId(), skill.getName(), docId);
        } catch (Exception e) {
            log.error("[Skill RAG] 技能向量化写入异常, skillId={}", skill.getId(), e);
        }
    }

    @Override
    @Async
    public void asyncDeleteSkillVector(Long skillId) {
        if (skillId == null) {
            return;
        }
        try {
            List<AiModel> models = modelService.getModelListByStatusAndType(
                    CommonStatusEnum.ENABLE.getStatus(),
                    AiModelTypeEnum.EMBEDDING.getType(),
                    null
            );
            if (CollUtil.isEmpty(models)) {
                return;
            }
            Long embeddingModelId = models.get(0).getId();
            VectorStore vectorStore = modelService.getOrCreateVectorStore(embeddingModelId, SKILL_METADATA_TYPES);
            if (vectorStore == null) {
                return;
            }

            String docId = getSkillDocumentId(skillId);
            vectorStore.delete(List.of(docId));
            log.info("[Skill RAG] 成功从 Qdrant 向量库删除技能向量, skillId={}, docId={}", skillId, docId);
        } catch (Exception e) {
            log.error("[Skill RAG] 从 Qdrant 向量库删除技能向量发生异常, skillId={}", skillId, e);
        }
    }

    @Override
    public List<Long> searchSkillIds(String queryText, int topK) {
        if (StrUtil.isBlank(queryText)) {
            return List.of();
        }
        try {
            List<AiModel> models = modelService.getModelListByStatusAndType(
                    CommonStatusEnum.ENABLE.getStatus(),
                    AiModelTypeEnum.EMBEDDING.getType(),
                    null
            );
            if (CollUtil.isEmpty(models)) {
                return List.of();
            }
            Long embeddingModelId = models.get(0).getId();
            VectorStore vectorStore = modelService.getOrCreateVectorStore(embeddingModelId, SKILL_METADATA_TYPES);
            if (vectorStore == null) {
                return List.of();
            }

            FilterExpressionBuilder b = new FilterExpressionBuilder();
            Filter.Expression filter = b.eq("msgType", "skill_vector").build();

            List<Document> documents = vectorStore.similaritySearch(
                    SearchRequest.builder()
                            .query(queryText)
                            .topK(Math.max(1, topK))
                            .filterExpression(filter)
                            .build()
            );

            if (CollUtil.isEmpty(documents)) {
                return List.of();
            }

            return documents.stream()
                    .map(doc -> doc.getMetadata().get("skillId"))
                    .filter(Objects::nonNull)
                    .map(obj -> Long.parseLong(obj.toString()))
                    .distinct()
                    .toList();
        } catch (Exception e) {
            log.warn("[Skill RAG] 检索相似技能发生异常, query: {}", queryText, e);
            return List.of();
        }
    }
}
