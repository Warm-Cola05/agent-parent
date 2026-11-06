package com.szb.agent.admin.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.szb.agent.admin.common.enums.CommonStatusEnum;
import com.szb.agent.admin.common.pojo.BaseEntity;
import com.szb.agent.admin.tool.WeatherToolFunction;
import lombok.*;

/**
 * AI 工具 DO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
@TableName("ai_tool")
public class AiTool extends BaseEntity {

    /**
     * 工具编号
     */
    @TableId(type = IdType.AUTO)
    private Long id;
    /**
     * 工具名称
     * <p>
     * 对应 Bean 的名字，例如说：
     * {@link WeatherToolFunction} 的 Bean 名字是 weather_query
     */
    private String name;
    /**
     * 工具描述
     */
    private String description;
    /**
     * 状态
     * <p>
     * 枚举 {@link CommonStatusEnum}
     */
    private Integer status;

}