package com.szb.agent.admin.controller.admin.vo.skill;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * AI 动态技能创建/修改 Request VO
 */
@Data
public class AiSkillSaveReqVO {

    /**
     * 技能编号
     */
    private Long id;

    /**
     * 技能唯一标识编码
     */
    @NotEmpty(message = "技能编码不能为空")
    private String name;

    /**
     * 技能显示名称
     */
    @NotEmpty(message = "技能名称不能为空")
    private String displayName;

    /**
     * 技能描述
     */
    private String description;

    /**
     * 脚本语言类型: GROOVY, JAVASCRIPT, PYTHON
     */
    @NotEmpty(message = "脚本类型不能为空")
    private String scriptType;

    /**
     * 技能源码脚本
     */
    @NotEmpty(message = "技能源码不能为空")
    private String scriptCode;

    /**
     * 参数 JSON Schema
     */
    private String inputSchema;

    /**
     * 状态
     */
    @NotNull(message = "状态不能为空")
    private Integer status;

}
