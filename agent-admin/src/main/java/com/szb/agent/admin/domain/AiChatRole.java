package com.szb.agent.admin.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.szb.agent.admin.common.enums.CommonStatusEnum;
import com.szb.agent.admin.common.pojo.BaseEntity;
import com.szb.agent.admin.common.type.LongListTypeHandler;
import com.szb.agent.admin.common.type.StringListTypeHandler;
import lombok.*;

import java.util.List;

/**
 * AI 聊天角色 DO
 */

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
@TableName(value = "ai_chat_role", autoResultMap = true)
public class AiChatRole extends BaseEntity {

    /**
     * 编号
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 角色业务唯一编码
     */
    private String code;
    /**
     * 角色名称
     */
    private String name;
    /**
     * 角色头像
     */
    private String avatar;
    /**
     * 角色分类
     */
    private String category;
    /**
     * 角色描述
     */
    private String description;
    /**
     * 角色设定
     */
    private String systemMessage;
    /**
     * 用户编号
     * <p>
     * 关联 AdminUser 的 userId 字段
     */
    private Long userId;
    /**
     * 模型编号
     * <p>
     * 关联 {@link AiModel#getId()} 字段
     */
    private Long modelId;
    /**
     * 引用的知识库编号列表
     * <p>
     * 关联 {@link AiKnowledge#getId()} 字段
     */
    @TableField(typeHandler = LongListTypeHandler.class)
    private List<Long> knowledgeIds;
    /**
     * 引用的工具编号列表
     * <p>
     * 关联 {@link AiTool#getId()} 字段
     */
    @TableField(typeHandler = LongListTypeHandler.class)
    private List<Long> toolIds;
    /**
     * 引用的动态技能编号列表
     * <p>
     * 关联 {@link AiSkill#getId()} 字段
     */
    @TableField(typeHandler = LongListTypeHandler.class)
    private List<Long> skillIds;
    /**
     * 引用的 MCP Client 名字列表
     * <p>
     * 关联 spring.ai.mcp.client 下的名字
     */
    @TableField(typeHandler = StringListTypeHandler.class)
    private List<String> mcpClientNames;
    /**
     * 引用的动态 MCP 服务编号列表
     * <p>
     * 关联 ai_mcp_server 的 id 字段
     */
    @TableField(typeHandler = LongListTypeHandler.class)
    private List<Long> mcpServerIds;
    /**
     * 是否公开
     * <p>
     * 1. true - 公开；由管理员在【角色管理】所创建
     * 2. false - 私有；由个人在【我的角色】所创建
     */
    private Boolean publicStatus;
    /**
     * 排序值
     */
    private Integer sort;
    /**
     * 状态
     * <p>
     * 枚举 {@link CommonStatusEnum}
     */
    private Integer status;

}
