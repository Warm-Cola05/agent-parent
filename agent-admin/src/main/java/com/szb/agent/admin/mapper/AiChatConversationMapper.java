package com.szb.agent.admin.mapper;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;

import com.szb.agent.admin.common.mybatis.BaseMapperX;
import com.szb.agent.admin.common.mybatis.LambdaQueryWrapperX;
import com.szb.agent.admin.common.pojo.PageResult;
import com.szb.agent.admin.domain.AiChatConversation;
import com.szb.agent.admin.controller.admin.vo.AiChatConversationPageReqVO;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface AiChatConversationMapper extends BaseMapperX<AiChatConversation> {

    default List<AiChatConversation> selectListByUserId(Long userId) {
        return selectList(new LambdaQueryWrapper<AiChatConversation>()
                .eq(AiChatConversation::getUserId, userId)
                .orderByDesc(AiChatConversation::getPinned)
                .orderByDesc(AiChatConversation::getPinnedTime)
                .orderByDesc(AiChatConversation::getId));
    }

    default PageResult<AiChatConversation> selectAiConversationPage(AiChatConversationPageReqVO pageReqVO) {
        return selectPage(pageReqVO, new LambdaQueryWrapperX<AiChatConversation>()
                .eqIfPresent(AiChatConversation::getUserId, pageReqVO.getUserId())
                .likeIfPresent(AiChatConversation::getTitle, pageReqVO.getTitle())
                .betweenIfPresent(AiChatConversation::getCreateTime, pageReqVO.getCreateTime())
                .orderByDesc(AiChatConversation::getId)
        );
    }
}
