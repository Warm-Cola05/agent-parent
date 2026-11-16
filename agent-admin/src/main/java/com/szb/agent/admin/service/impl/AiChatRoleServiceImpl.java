package com.szb.agent.admin.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import com.szb.agent.admin.common.enums.CommonStatusEnum;
import com.szb.agent.admin.common.pojo.PageResult;
import com.szb.agent.admin.common.util.object.BeanUtils;
import com.szb.agent.admin.controller.admin.vo.AiChatRolePageReqVO;
import com.szb.agent.admin.controller.admin.vo.AiChatRoleSaveReqVO;
import com.szb.agent.admin.domain.AiChatRole;
import com.szb.agent.admin.mapper.AiChatRoleMapper;
import com.szb.agent.admin.service.AiChatRoleService;
import com.szb.agent.admin.service.AiKnowledgeService;
import com.szb.agent.admin.service.AiSkillService;
import com.szb.agent.admin.service.AiToolService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.Collections;
import java.util.List;

import static com.szb.agent.admin.common.constants.ErrorCodeConstants.CHAT_ROLE_DISABLE;
import static com.szb.agent.admin.common.constants.ErrorCodeConstants.CHAT_ROLE_NOT_EXISTS;
import static com.szb.agent.admin.common.exception.util.ServiceExceptionUtil.exception;
import static com.szb.agent.admin.common.util.collection.CollectionUtils.convertList;

/**
 * AI 聊天角色 Service 实现类
 */
@Slf4j
@Service
public class AiChatRoleServiceImpl implements AiChatRoleService {

    @Resource
    private AiChatRoleMapper chatRoleMapper;

    @Resource
    private AiKnowledgeService knowledgeService;
    
    @Resource
    private AiToolService toolService;

    @Resource
    private AiSkillService skillService;

    @Override
    public Long createChatRole(AiChatRoleSaveReqVO createReqVO) {
        //  校验传入的知识库编号列表对应的文档是否存在
        validateDocuments(createReqVO.getKnowledgeIds());
        //  校验传入的工具编号列表对应的工具是否存在
        validateTools(createReqVO.getToolIds());
        //  校验传入的动态技能编号列表对应的技能是否存在
        validateSkills(createReqVO.getSkillIds());

        //  将创建角色的请求对象转换为 AI 聊天角色实体对象
        AiChatRole chatRole = BeanUtils.toBean(createReqVO, AiChatRole.class)
                //  自动生成雪花 ID 并将其作为该角色的业务唯一编码设置到角色实体中，防止数据库级别非空约束报错
                .setCode(IdUtil.getSnowflakeNextIdStr()); // 自动生成业务唯一编码，防止数据库级别非空约束报错
        //  调用 Mapper 的 insert 方法将角色实体保存入数据库中
        chatRoleMapper.insert(chatRole);
        //  获取并返回新保存角色的唯一主键 ID
        return chatRole.getId();
    }

    @Override
    public Long createMyChatRole(AiChatRoleSaveReqVO createReqVO, Long userId) {
        //  校验传入的知识库编号列表对应的文档是否存在
        validateDocuments(createReqVO.getKnowledgeIds());
        //  校验传入的工具编号列表对应的工具是否存在
        validateTools(createReqVO.getToolIds());
        //  校验传入的动态技能编号列表对应的技能是否存在
        validateSkills(createReqVO.getSkillIds());

        //  将创建角色的请求对象转换为 AI 聊天角色实体对象
        AiChatRole chatRole = BeanUtils.toBean(createReqVO, AiChatRole.class)
                //  自动生成雪花 ID 并将其作为该角色的业务唯一编码设置到角色实体中
                .setCode(IdUtil.getSnowflakeNextIdStr()) // 自动生成业务唯一编码
                //  设置创建该角色的用户编号为当前用户编号
                .setUserId(userId)
                //  设置聊天角色的初始状态为启用状态
                .setStatus(CommonStatusEnum.ENABLE.getStatus())
                //  设置聊天角色的是否公开属性为假（默认为私有，不公开）
                .setPublicStatus(false);
        //  调用 Mapper 的 insert 方法将用户的角色实体插入数据库
        chatRoleMapper.insert(chatRole);
        //  返回保存成功后角色的唯一主键 ID
        return chatRole.getId();
    }

    @Override
    public void updateChatRole(AiChatRoleSaveReqVO updateReqVO) {
        //  校验更新传入的角色编号对应的聊天角色是否存在，不存在则抛出异常
        validateChatRoleExists(updateReqVO.getId());
        //  校验传入的知识库编号列表对应的文档是否存在
        validateDocuments(updateReqVO.getKnowledgeIds());
        //  校验传入的工具编号列表对应的工具是否存在
        validateTools(updateReqVO.getToolIds());
        //  校验传入的动态技能编号列表对应的技能是否存在
        validateSkills(updateReqVO.getSkillIds());

        //  将更新角色的请求值对象转换为 AI 聊天角色实体对象
        AiChatRole updateObj = BeanUtils.toBean(updateReqVO, AiChatRole.class);
        //  调用 Mapper 的 updateById 方法根据主键 ID 更新聊天角色的信息
        chatRoleMapper.updateById(updateObj);
    }

    @Override
    public void updateMyChatRole(AiChatRoleSaveReqVO updateReqVO, Long userId) {
        //  校验更新传入的角色编号对应的聊天角色是否存在并返回角色实体对象
        AiChatRole chatRole = validateChatRoleExists(updateReqVO.getId());
        //  判断数据库中该角色的用户编号是否与当前用户编号不相等
        if (ObjectUtil.notEqual(chatRole.getUserId(), userId)) {
            //  若用户编号不匹配，则说明角色不存在或者无权修改，抛出角色不存在的业务异常
            throw exception(CHAT_ROLE_NOT_EXISTS);
        }
        //  校验更新传入的知识库编号列表对应的文档是否存在
        validateDocuments(updateReqVO.getKnowledgeIds());
        //  校验更新传入的工具编号列表对应的工具是否存在
        validateTools(updateReqVO.getToolIds());
        //  校验传入的动态技能编号列表对应的技能是否存在
        validateSkills(updateReqVO.getSkillIds());

        //  将更新角色的请求值对象转换为 AI 聊天角色实体对象
        AiChatRole updateObj = BeanUtils.toBean(updateReqVO, AiChatRole.class);
        //  调用 Mapper 的 updateById 方法更新数据库中的聊天角色记录
        chatRoleMapper.updateById(updateObj);
    }

    /**
     * 校验知识库是否存在
     *
     * @param knowledgeIds 知识库编号列表
     */
    private void validateDocuments(List<Long> knowledgeIds) {
        //  判断传入的知识库 ID 集合是否为空（包括 null 和空集合）
        if (CollUtil.isEmpty(knowledgeIds)) {
            //  若为空则直接返回，无需后续校验
            return;
        }
        //  遍历知识库 ID 集合，对每个知识库 ID 调用 knowledgeService 的 validateKnowledgeExists 方法校验其是否存在
        knowledgeIds.forEach(knowledgeService::validateKnowledgeExists);
    }

    /**
     * 校验工具是否存在
     *
     * @param toolIds 工具编号列表
     */
    private void validateTools(List<Long> toolIds) {
        //  判断传入的工具 ID 集合是否为空（包括 null 和空集合）
        if (CollUtil.isEmpty(toolIds)) {
            //  若为空则直接返回，无需后续校验
            return;
        }
        //  遍历工具 ID 集合，对每个工具 ID 调用 toolService 的 validateToolExists 方法校验该工具是否存在
        toolIds.forEach(toolService::validateToolExists);
    }

    /**
     * 校验动态技能是否存在
     *
     * @param skillIds 动态技能编号列表
     */
    private void validateSkills(List<Long> skillIds) {
        if (CollUtil.isEmpty(skillIds)) {
            return;
        }
        skillIds.forEach(skillService::validateSkillExists);
    }

    @Override
    public void deleteChatRole(Long id) {
        //  校验欲删除的角色 ID 对应的聊天角色是否存在，不存在则抛出异常
        validateChatRoleExists(id);
        //  调用 Mapper 的 deleteById 方法根据主键 ID 删除数据库中的聊天角色记录
        chatRoleMapper.deleteById(id);
    }

    @Override
    public void deleteChatRoleMy(Long id, Long userId) {
        //  校验要删除的角色 ID 对应的聊天角色是否存在，并获取对应的聊天角色对象
        AiChatRole chatRole = validateChatRoleExists(id);
        //  判断该聊天角色的创建用户 ID 是否与当前登录的用户 ID 不相等
        if (ObjectUtil.notEqual(chatRole.getUserId(), userId)) {
            //  如果不相等，说明该角色不存在或无权操作，抛出角色不存在的业务异常
            throw exception(CHAT_ROLE_NOT_EXISTS);
        }
        //  调用 Mapper 的 deleteById 方法根据主键 ID 从数据库中删除该聊天角色记录
        chatRoleMapper.deleteById(id);
    }

    private AiChatRole validateChatRoleExists(Long id) {
        //  根据角色 ID 调用 Mapper 从数据库中查询对应的聊天角色记录
        AiChatRole chatRole = chatRoleMapper.selectById(id);
        //  判断查询出来的聊天角色记录是否为 null
        if (chatRole == null) {
            //  如果聊天角色不存在，则抛出聊天角色不存在的业务异常
            throw exception(CHAT_ROLE_NOT_EXISTS);
        }
        //  返回查询到且确定存在的聊天角色对象
        return chatRole;
    }

    @Override
    public AiChatRole getChatRole(Long id) {
        //  调用 Mapper 的 selectById 方法根据聊天角色的主键 ID 查询对应的记录并直接返回
        return chatRoleMapper.selectById(id);
    }

    @Override
    public List<AiChatRole> getChatRoleList(Collection<Long> ids) {
        //  判断传入的角色 ID 集合是否为空（包括 null 和空集合）
        if (CollUtil.isEmpty(ids)) {
            //  若 ID 集合为空，则直接返回空列表，避免执行数据库的 in 查询
            return Collections.emptyList();
        }
        //  调用 Mapper 的 selectByIds 方法批量查询对应 ID 列表的聊天角色集合并返回
        return chatRoleMapper.selectByIds(ids);
    }

    @Override
    public AiChatRole validateChatRole(Long id) {
        //  调用 validateChatRoleExists 校验角色 ID 对应的记录是否存在并获取对应实体对象
        AiChatRole chatRole = validateChatRoleExists(id);
        //  判断该聊天角色的状态是否为禁用状态
        if (CommonStatusEnum.isDisable(chatRole.getStatus())) {
            //  若角色处于禁用状态，抛出聊天角色已被禁用的业务异常并传入角色名称
            throw exception(CHAT_ROLE_DISABLE, chatRole.getName());
        }
        //  返回校验通过的聊天角色对象
        return chatRole;
    }

    @Override
    public PageResult<AiChatRole> getChatRolePage(AiChatRolePageReqVO pageReqVO) {
        //  调用 Mapper 的 selectPage 方法，根据分页请求参数条件查询角色分页结果并返回
        return chatRoleMapper.selectPage(pageReqVO);
    }

    @Override
    public PageResult<AiChatRole> getChatRoleMyPage(AiChatRolePageReqVO pageReqVO, Long userId) {
        //  调用 Mapper 的 selectPageByMy 方法，传入分页请求和当前用户 ID 以查询该用户所属的角色分页结果并返回
        return chatRoleMapper.selectPageByMy(pageReqVO, userId);
    }

    @Override
    public List<String> getChatRoleCategoryList() {
        //  调用 Mapper 的 selectListGroupByCategory 方法，查询出所有启用状态的角色列表
        List<AiChatRole> list = chatRoleMapper.selectListGroupByCategory(CommonStatusEnum.ENABLE.getStatus());
        //  将查询出的角色列表转换为分类名称字符串列表，提取 category 字段
        return convertList(list, AiChatRole::getCategory,
                //  过滤掉对象为 null 或分类字段为空白字符的数据
                role -> role != null && StrUtil.isNotBlank(role.getCategory()));
    }

    @Override
    public List<AiChatRole> getChatRoleListByName(String name) {
        //  调用 Mapper 的 selectListByName 方法，根据角色名称模糊或精确匹配查询聊天角色列表并返回
        return chatRoleMapper.selectListByName(name);
    }

}
