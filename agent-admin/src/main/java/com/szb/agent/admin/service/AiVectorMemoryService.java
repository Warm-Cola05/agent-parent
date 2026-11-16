package com.szb.agent.admin.service;

import com.szb.agent.admin.domain.AiChatMessage;
import com.szb.agent.admin.domain.AiSkill;

import java.util.List;

/**
 * 长期记忆与动态技能向量化服务接口
 */
public interface AiVectorMemoryService {

    /**
     * 异步提取并向向量数据库写入长期记忆对。
     *
     * @param userMsg      用户消息实体
     * @param assistantMsg 助手消息实体
     */
    void asyncVectorizeChatPair(AiChatMessage userMsg, AiChatMessage assistantMsg);

    /**
     * 异步为动态技能提取语义向量并写入 Qdrant 向量库（用于海量 Skill RAG 检索降噪）
     *
     * @param skill 技能实体
     */
    void asyncVectorizeSkill(AiSkill skill);

    /**
     * 根据用户意图文本检索语义最匹配的技能 ID 列表
     *
     * @param queryText 用户输入文本或问题
     * @param topK      最多返回的候选技能数量
     * @return 匹配的技能 ID 列表
     */
    List<Long> searchSkillIds(String queryText, int topK);

    /**
     * 异步从向量数据库中删除指定技能的语义向量
     *
     * @param skillId 技能 ID
     */
    void asyncDeleteSkillVector(Long skillId);
}
