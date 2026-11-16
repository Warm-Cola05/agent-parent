package com.szb.agent.admin.controller.admin.vo.skill;

import com.szb.agent.admin.common.pojo.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

import static com.szb.agent.admin.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

/**
 * AI 动态技能分页 Request VO
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AiSkillPageReqVO extends PageParam {

    /**
     * 技能编码或名称关键词
     */
    private String name;

    /**
     * 脚本语言类型
     */
    private String scriptType;

    /**
     * 状态
     */
    private Integer status;

    /**
     * 创建时间
     */
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] createTime;

}
