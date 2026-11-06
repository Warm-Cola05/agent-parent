package com.szb.agent.admin.mapper;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.map.MapUtil;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.szb.agent.admin.common.mybatis.BaseMapperX;
import com.szb.agent.admin.common.mybatis.LambdaQueryWrapperX;
import com.szb.agent.admin.common.pojo.PageResult;
import com.szb.agent.admin.common.util.collection.CollectionUtils;
import com.szb.agent.admin.domain.AiChatMessage;
import com.szb.agent.admin.controller.admin.vo.AiChatMessagePageReqVO;
import org.apache.ibatis.annotations.Mapper;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * AI 聊天对话 Mapper
 */
@Mapper
public interface AiChatMessageMapper extends BaseMapperX<AiChatMessage> {

    default List<AiChatMessage> selectListByConversationId(Long conversationId) {
        return selectList(new LambdaQueryWrapperX<AiChatMessage>()
                .eq(AiChatMessage::getConversationId, conversationId)
                .orderByAsc(AiChatMessage::getId));
    }

    default Map<Long, Integer> selectCountMapByConversationId(Collection<Long> conversationIds) {
        // SQL count 查询
        List<Map<String, Object>> result = selectMaps(new QueryWrapper<AiChatMessage>()
                .select("COUNT(id) AS count, conversation_id AS conversationId")
                .in("conversation_id", conversationIds)
                .groupBy("conversation_id"));
        if (CollUtil.isEmpty(result)) {
            return Collections.emptyMap();
        }
        // 转换数据
        return CollectionUtils.convertMap(result,
                record -> MapUtil.getLong(record, "conversationId"),
                record -> MapUtil.getInt(record, "count"));
    }

    default PageResult<AiChatMessage> selectPage(AiChatMessagePageReqVO pageReqVO) {
        return selectPage(pageReqVO, new LambdaQueryWrapperX<AiChatMessage>()
                .eqIfPresent(AiChatMessage::getConversationId, pageReqVO.getConversationId())
                .eqIfPresent(AiChatMessage::getUserId, pageReqVO.getUserId())
                .likeIfPresent(AiChatMessage::getContent, pageReqVO.getContent())
                .betweenIfPresent(AiChatMessage::getCreateTime, pageReqVO.getCreateTime())
                .orderByDesc(AiChatMessage::getId));
    }

}
