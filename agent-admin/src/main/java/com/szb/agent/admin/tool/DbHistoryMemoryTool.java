package com.szb.agent.admin.tool;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.szb.agent.admin.domain.AiChatMessage;
import com.szb.agent.admin.mapper.AiChatMessageMapper;
import com.szb.agent.admin.util.AiUtils;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 长期历史记忆回溯工具（数据库版本）。
 * 采用 MyBatis-Plus 从 MySQL 检索较早前的对话记录。
 */
@Component
public class DbHistoryMemoryTool implements BaseTool {

    @Resource
    private AiChatMessageMapper chatMessageMapper;

    /**
     * 查询当前会话在数据库中的较早历史聊天记录。
     *
     * @param query 检索的关键词或查询意图
     * @param toolContext Spring AI 注入的工具上下文，包含当前会话 ID
     * @return 查找到的历史对话记录字符串
     */
    @Tool(name = "query_historical_conversations",
          description = "查询当前会话在数据库中的较早历史聊天记录。当用户问及很久以前讨论过的内容、或者上下文对话中不存在的历史事实时调用。参数 query 是要查询的历史内容的关键字或简要意图。")
    public String queryHistoricalConversations(String query, ToolContext toolContext) {
        if (toolContext == null || toolContext.getContext() == null) {
            return "【错误】无法获取 ToolContext，查询失败。";
        }
        
        // 从 ToolContext 中获取当前会话的 ID
        Long conversationId = (Long) toolContext.getContext().get(AiUtils.TOOL_CONTEXT_CONVERSATION_ID);
        if (conversationId == null) {
            return "【错误】无法在 ToolContext 中获取 CONVERSATION_ID，长期记忆查询失败。";
        }

        // 构造查询：查询对应会话的历史消息
        LambdaQueryWrapper<AiChatMessage> queryWrapper = new LambdaQueryWrapper<AiChatMessage>()
                .eq(AiChatMessage::getConversationId, conversationId);

        // 如果提供了解索词，则加入模糊查询限制以缩小范围
        if (StrUtil.isNotBlank(query)) {
            queryWrapper.and(wrapper -> wrapper
                    .like(AiChatMessage::getContent, query)
                    .or()
                    .like(AiChatMessage::getReasoningContent, query));
        }

        // 默认按时间倒序排列，限制返回最近的 20 条符合条件的记录
        queryWrapper.orderByDesc(AiChatMessage::getId).last("LIMIT 20");

        List<AiChatMessage> messages = chatMessageMapper.selectList(queryWrapper);
        if (CollUtil.isEmpty(messages)) {
            return String.format("【查询结果】未能在长期存档中找到与 '%s' 相关的历史消息记录。", query);
        }

        // 翻转回时间正序排列
        CollUtil.reverse(messages);

        // 拼接成可读的聊天历史日志文本返回给模型
        String historyLog = messages.stream().map(msg -> {
            String sender = "user".equalsIgnoreCase(msg.getType()) ? "用户" : "助手";
            return String.format("[%s]: %s", sender, msg.getContent());
        }).collect(Collectors.joining("\n"));

        return "【已成功查询到相关的长期历史对话记录】:\n" + historyLog;
    }
}
