package com.szb.agent.admin.skill;

import cn.hutool.core.util.StrUtil;
import com.szb.agent.admin.domain.AiSkill;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;

import java.util.function.BiFunction;

/**
 * 动态 Skill 工具回调实现类
 * <p>
 * 将数据库中动态热加载的 AiSkill 包装为 Spring AI 可调用的 ToolCallback
 */
@Slf4j
public class DynamicSkillToolCallback implements ToolCallback {

    private final ToolDefinition toolDefinition;
    @Getter
    private final AiSkill skill;
    private final BiFunction<AiSkill, String, String> executor;

    public DynamicSkillToolCallback(AiSkill skill, BiFunction<AiSkill, String, String> executor) {
        this.skill = skill;
        this.executor = executor;
        String schema = StrUtil.blankToDefault(skill.getInputSchema(), "{\"type\":\"object\",\"properties\":{}}");
        this.toolDefinition = ToolDefinition.builder()
                .name(skill.getName())
                .description(StrUtil.nullToDefault(skill.getDescription(), skill.getDisplayName()))
                .inputSchema(schema)
                .build();
    }

    @Override
    public ToolDefinition getToolDefinition() {
        return this.toolDefinition;
    }

    @Override
    public String call(String arguments) {
        log.info("[DynamicSkillToolCallback] 触发动态技能回调, name: {}, arguments: {}", skill.getName(), arguments);
        try {
            return executor.apply(skill, arguments);
        } catch (Exception e) {
            log.error("[DynamicSkillToolCallback] 技能执行失败, name: {}", skill.getName(), e);
            return "技能执行发生错误: " + e.getMessage();
        }
    }
}
