package com.szb.agent.admin.controller.admin.vo.skill;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * AI 动态技能 Response VO
 */
@Data
public class AiSkillRespVO {

    private Long id;

    private String name;

    private String displayName;

    private String description;

    private String scriptType;

    private String scriptCode;

    private String inputSchema;

    private Integer status;

    private LocalDateTime createTime;

}
