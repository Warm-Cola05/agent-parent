package com.szb.agent.admin.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.szb.agent.admin.common.enums.CommonStatusEnum;
import com.szb.agent.admin.common.pojo.BaseEntity;
import lombok.*;

/**
 * AI 动态技能 DO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
@TableName("ai_skill")
public class AiSkill extends BaseEntity {

    /**
     * 技能编号
     */
    @TableId(type = IdType.AUTO)
    private Long id;
    /**
     * 技能唯一标识编码 (如 python_data_cleaner)
     */
    private String name;
    /**
     * 技能显示名称 (如 Python 数据清洗器)
     */
    private String displayName;
    /**
     * 技能功能描述说明 (用于 LLM 识别与向量检索)
     */
    private String description;
    /**
     * 脚本语言类型: GROOVY, JAVASCRIPT, PYTHON
     */
    private String scriptType;
    /**
     * 技能可执行源码脚本
     */
    private String scriptCode;
    /**
     * 输入参数 JSON Schema 描述定义
     */
    private String inputSchema;
    /**
     * 状态
     * <p>
     * 枚举 {@link CommonStatusEnum}
     */
    private Integer status;

}
