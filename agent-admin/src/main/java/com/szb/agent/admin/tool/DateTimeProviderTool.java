package com.szb.agent.admin.tool;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * 实时系统日期时间提供工具。
 * 解决大模型没有时间概念、无法识别“今天”、“下周”等时间词汇的痛点。
 */
@Component
public class DateTimeProviderTool implements BaseTool {

    private static final DateTimeFormatter DATE_TIME_FORMATTER = 
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    
    private static final DateTimeFormatter WEEKDAY_FORMATTER = 
            DateTimeFormatter.ofPattern("EEEE", Locale.CHINESE);

    /**
     * 获取当前的实时日期时间、星期几。
     *
     * @return 当前日期时间报告字符串
     */
    @Tool(name = "datetime_provider", 
          description = "获取服务器当前的实时日期时间、星期几，用于处理与今天、昨天、未来日期相关的查询")
    public String getCurrentDateTime() {
        LocalDateTime now = LocalDateTime.now();
        String formatted = now.format(DATE_TIME_FORMATTER);
        String weekday = now.format(WEEKDAY_FORMATTER);
        return String.format("【实时系统时间】\n" +
                "- 当前日期与时间: %s\n" +
                "- 星期: %s", formatted, weekday);
    }
}
