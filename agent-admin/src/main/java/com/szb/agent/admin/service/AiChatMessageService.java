package com.szb.agent.admin.service;

import com.szb.agent.admin.common.pojo.CommonResult;
import com.szb.agent.admin.common.pojo.PageResult;
import com.szb.agent.admin.controller.admin.vo.AiChatMessagePageReqVO;
import com.szb.agent.admin.controller.admin.vo.AiChatMessageSaveReqVo;
import com.szb.agent.admin.controller.admin.vo.AiChatMessageSendReqVO;
import com.szb.agent.admin.controller.admin.vo.AiChatMessageSendRespVO;
import com.szb.agent.admin.domain.AiChatMessage;
import reactor.core.publisher.Flux;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * AI 聊天消息 Service 接口
 *
 * @author fansili
 */
public interface AiChatMessageService {

    /**
     * 保存/插入单条聊天消息
     *
     * @param saveReqVo 保存信息
     * @return 消息编号
     */
    Long saveChatMessage(AiChatMessageSaveReqVo saveReqVo);

    /**
     * 发送消息
     *
     * @param sendReqVO 发送信息
     * @param userId    用户编号
     * @return 发送结果
     */
    AiChatMessageSendRespVO sendMessage(AiChatMessageSendReqVO sendReqVO, Long userId);

    /**
     * 发送消息
     *
     * @param sendReqVO 发送信息
     * @param userId    用户编号
     * @return 发送结果
     */
    Flux<CommonResult<AiChatMessageSendRespVO>> sendChatMessageStream(AiChatMessageSendReqVO sendReqVO, Long userId);

    /**
     * 获得指定对话的消息列表
     *
     * @param conversationId 对话编号
     * @return 消息列表
     */
    List<AiChatMessage> getChatMessageListByConversationId(Long conversationId);

    /**
     * 删除消息
     *
     * @param id     消息编号
     * @param userId 用户编号
     */
    void deleteChatMessage(Long id, Long userId);

    /**
     * 删除指定对话的消息
     *
     * @param conversationId 对话编号
     * @param userId         用户编号
     */
    void deleteChatMessageByConversationId(Long conversationId, Long userId);

    /**
     * 【管理员】删除消息
     *
     * @param id 消息编号
     */
    void deleteChatMessageByAdmin(Long id);

    /**
     * 获得聊天对话的消息数量 Map
     *
     * @param conversationIds 对话编号数组
     * @return 消息数量 Map
     */
    Map<Long, Integer> getChatMessageCountMap(Collection<Long> conversationIds);

    /**
     * 获得聊天消息的分页
     *
     * @param pageReqVO 分页查询
     * @return 聊天消息的分页
     */
    PageResult<AiChatMessage> getChatMessagePage(AiChatMessagePageReqVO pageReqVO);

    /**
     * 完成聊天消息：更新 AI 响应内容
     *
     * @param messageId        消息编号
     * @param content          回复内容
     * @param reasoningContent 推理内容
     */
    void completeChatMessage(Long messageId, String content, String reasoningContent);

    /**
     * 失败/取消聊天消息
     *
     * @param messageId        消息编号
     * @param content          回复内容
     * @param reasoningContent 推理内容
     */
    void failChatMessage(Long messageId, String content, String reasoningContent);

}
