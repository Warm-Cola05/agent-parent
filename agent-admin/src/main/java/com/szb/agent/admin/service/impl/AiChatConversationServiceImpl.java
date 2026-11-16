package com.szb.agent.admin.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.szb.agent.admin.common.mybatis.LambdaQueryWrapperX;
import com.szb.agent.admin.common.pojo.PageResult;
import com.szb.agent.admin.common.util.collection.CollectionUtils;
import com.szb.agent.admin.controller.admin.vo.AiChatConversationPageReqVO;
import com.szb.agent.admin.domain.AiChatConversation;
import com.szb.agent.admin.domain.AiChatMessage;
import com.szb.agent.admin.domain.AiChatRole;
import com.szb.agent.admin.domain.AiModel;
import com.szb.agent.admin.mapper.AiChatConversationMapper;
import com.szb.agent.admin.mapper.AiChatMessageMapper;
import com.szb.agent.admin.service.AiChatConversationService;
import com.szb.agent.admin.service.AiChatRoleService;
import com.szb.agent.admin.service.AiModelService;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static com.szb.agent.admin.common.constants.ErrorCodeConstants.CHAT_CONVERSATION_NOT_EXISTS;
import static com.szb.agent.admin.common.exception.util.ServiceExceptionUtil.exception;

/**
 * AI 聊天会话 Service 实现类
 */
@Service
public class AiChatConversationServiceImpl implements AiChatConversationService {

    @Resource
    private AiChatConversationMapper chatConversationMapper;

    @Resource
    private AiChatMessageMapper chatMessageMapper;

    @Resource
    private AiChatRoleService chatRoleService;

    @Resource
    private AiModelService modelService;

    @Override
    public Long createChatConversationMy(AiChatConversation createReqVO, Long userId) {
        //  校验会话的编码，如果为空，则使用雪花算法生成唯一编码字符并设置
        if (createReqVO.getCode() == null) {
            //  使用 IdUtil 生成雪花算法 ID 字符串作为 Code
            createReqVO.setCode(IdUtil.getSnowflakeNextIdStr());
        }
        //  绑定会话属于的用户 ID
        createReqVO.setUserId(userId);
        //  判断置顶状态是否为空，如果为空则默认为不置顶
        if (createReqVO.getPinned() == null) {
            //  将 Pinned 设置为 false
            createReqVO.setPinned(false);
        }
        //  若会话标题为空，则设置其为默认会话标题 "新的会话"
        createReqVO.setTitle(StrUtil.blankToDefault(createReqVO.getTitle(), AiChatConversation.TITLE_DEFAULT));

        // 若 model 信息为空，尝试通过关联的角色 (roleId) 以及角色绑定的模型自动补齐兜底，防止出现“未知模型”
        if (StrUtil.isBlank(createReqVO.getModel()) && createReqVO.getRoleId() != null) {
            AiChatRole role = chatRoleService.getChatRole(createReqVO.getRoleId());
            if (role != null) {
                Long targetModelId = createReqVO.getModelId() != null ? createReqVO.getModelId() : role.getModelId();
                if (targetModelId != null) {
                    AiModel model = modelService.getModel(targetModelId);
                    if (model != null) {
                        createReqVO.setModel(model.getModel());
                        createReqVO.setModelId(model.getId());
                    }
                }
                if (StrUtil.isBlank(createReqVO.getSystemMessage()) && StrUtil.isNotBlank(role.getSystemMessage())) {
                    createReqVO.setSystemMessage(role.getSystemMessage());
                }
            }
        }

        //  向数据库插入该聊天会话记录
        chatConversationMapper.insert(createReqVO);
        //  返回会话的新增自增主键 ID
        return createReqVO.getId();
    }

    @Override
    public void updateChatConversationMy(AiChatConversation updateReqVO, Long userId) {
        //  校验要更新的会话在数据库中是否存在并返回原会话实体对象
        AiChatConversation conversation = validateChatConversationExists(updateReqVO.getId());
        //  校验当前操作人是否是该会话的拥有者，若不是则不允许修改
        if (ObjectUtil.notEqual(conversation.getUserId(), userId)) {
            //  抛出会话不存在的异常
            throw exception(CHAT_CONVERSATION_NOT_EXISTS);
        }
        //  更新数据库中该条聊天会话的字段记录
        chatConversationMapper.updateById(updateReqVO);
    }

    @Override
    public List<AiChatConversation> getChatConversationListByUserId(Long userId) {
        //  根据用户 ID 查出该用户名下的所有聊天会话记录并返回
        return chatConversationMapper.selectListByUserId(userId);
    }

    @Override
    public AiChatConversation getChatConversation(Long id) {
        //  根据主键 ID 直接查询聊天会话记录并返回
        return chatConversationMapper.selectById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteChatConversationMy(Long id, Long userId) {
        //  校验会话在数据库中是否存在
        AiChatConversation conversation = validateChatConversationExists(id);
        //  校验该会话是否属于当前操作的用户
        if (ObjectUtil.notEqual(conversation.getUserId(), userId)) {
            //  抛出会话不存在的权限/数据异常
            throw exception(CHAT_CONVERSATION_NOT_EXISTS);
        }
        //  级联删除属于该会话的全部历史聊天消息记录
        chatMessageMapper.delete(new LambdaQueryWrapperX<AiChatMessage>()
                .eq(AiChatMessage::getConversationId, id));
        //  在数据库中根据主键删除该聊天会话记录
        chatConversationMapper.deleteById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteChatConversationByAdmin(Long id) {
        //  管理员删除会话：首先校验会话是否存在
        validateChatConversationExists(id);
        // [comment] 级联删除该会话下的所有历史聊天消息
        chatMessageMapper.delete(new LambdaQueryWrapperX<AiChatMessage>()
                .eq(AiChatMessage::getConversationId, id));
        // [comment] 删除当前会话记录
        chatConversationMapper.deleteById(id);
    }

    @Override
    public AiChatConversation validateChatConversationExists(Long id) {
        //  根据主键 ID 查询会话记录
        AiChatConversation conversation = chatConversationMapper.selectById(id);
        //  如果查询不到，说明该会话不存在
        if (conversation == null) {
            //  抛出会话不存在异常
            throw exception(CHAT_CONVERSATION_NOT_EXISTS);
        }
        //  返回查询到的会话实体
        return conversation;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteChatConversationMyByUnpinned(Long userId) {
        //  构造条件查询器获取当前用户所有未被置顶的会话列表
        List<AiChatConversation> list = chatConversationMapper.selectList(new LambdaQueryWrapper<AiChatConversation>()
                .eq(AiChatConversation::getUserId, userId)
                .eq(AiChatConversation::getPinned, false));
        //  如果未置顶的会话列表为空，直接返回不执行后续删除
        if (CollUtil.isEmpty(list)) {
            //  直接结束执行
            return;
        }
        //  提取获取到的会话主键 ID 集合
        List<Long> ids = CollectionUtils.convertList(list, AiChatConversation::getId);
        //  级联批量删除这些会话关联的聊天消息
        chatMessageMapper.delete(new LambdaQueryWrapperX<AiChatMessage>()
                .in(AiChatMessage::getConversationId, ids));
        //  批量删除未置顶的会话数据本身
        chatConversationMapper.deleteByIds(ids);
    }

    @Override
    public PageResult<AiChatConversation> getChatConversationPage(AiChatConversationPageReqVO pageReqVO) {
        //  调用 Mapper 的分页查询方法，获取所有会话分页列表结果并返回
        return chatConversationMapper.selectAiConversationPage(pageReqVO);
    }
}
