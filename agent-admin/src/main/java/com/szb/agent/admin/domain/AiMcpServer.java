package com.szb.agent.admin.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.szb.agent.admin.common.pojo.BaseEntity;
import lombok.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * AI MCP 服务端配置 DO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
@TableName(value = "ai_mcp_server", autoResultMap = true)
public class AiMcpServer extends BaseEntity {

    /**
     * 服务 ID
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 服务名称
     */
    private String name;

    /**
     * 服务描述
     */
    private String description;

    /**
     * 传输协议类型：1=SSE, 2=Streamable HTTP, 3=Stdio
     */
    private Integer transportType;

    /**
     * 端点地址 (SSE / Streamable HTTP)
     */
    private String endpoint;

    /**
     * 启动命令 (Stdio: npx, uvx, node...)
     */
    private String command;

    /**
     * 命令参数数组 (Stdio)
     */
    @TableField(typeHandler = JacksonTypeHandler.class)
    private List<String> args;

    /**
     * 环境变量键值对 (Stdio)
     */
    @TableField(typeHandler = JacksonTypeHandler.class)
    private Map<String, String> envVars;

    /**
     * 认证方式：0=无认证, 1=API Key, 2=Bearer Token, 3=OAuth
     */
    private Integer authType;

    /**
     * 认证配置 (根据 authType 填写)
     */
    @TableField(typeHandler = JacksonTypeHandler.class)
    private Map<String, Object> authConfig;

    /**
     * 连接状态：connected, disconnected, error
     */
    private String status;

    /**
     * 提供的工具列表 / 能力项
     */
    @TableField(typeHandler = JacksonTypeHandler.class)
    private List<String> capabilities;

    /**
     * 最后连接测试时间
     */
    private LocalDateTime lastConnectDt;

}
