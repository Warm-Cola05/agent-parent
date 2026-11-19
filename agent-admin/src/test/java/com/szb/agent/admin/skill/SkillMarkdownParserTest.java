package com.szb.agent.admin.skill;

import com.szb.agent.admin.splitter.SkillMarkdownParser;
import com.szb.agent.admin.domain.AiSkill;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class SkillMarkdownParserTest {

    @Test
    public void testParseMeetingSummarySkill() {
        String markdown = """
                ---
                name: meeting_summary_expert
                display_name: 专业会议纪要梳理专家
                description: 适用于各类线上线下会议记录整理，自动提取参会人、讨论焦点、最终决议与待办事项。
                version: 1.0.0
                author: AgentDeveloper
                constraints:
                  - 严禁遗漏核心决议与待办任务
                  - 遇到未明确的信息一律如实标注，禁止虚构
                ---
                # 角色定位
                你是专业的企业行政与项目协作专家。
                
                # 任务目标
                根据用户输入的原始会议文本生成标准化排版纪要。
                """;

        AiSkill skill = SkillMarkdownParser.parse(markdown);

        assertNotNull(skill);
        assertEquals("meeting_summary_expert", skill.getName());
        assertEquals("专业会议纪要梳理专家", skill.getDisplayName());
        assertTrue(skill.getDescription().contains("会议记录整理"));
        assertEquals("SOP", skill.getScriptType());
        assertEquals(0, skill.getStatus());
        assertTrue(skill.getScriptCode().contains("【核心约束与红线规则】"));
        assertTrue(skill.getScriptCode().contains("严禁遗漏核心决议与待办任务"));
        assertTrue(skill.getScriptCode().contains("你是专业的企业行政与项目协作专家"));
        assertNotNull(skill.getInputSchema());
    }

    @Test
    public void testParseGroovyScriptSkill() {
        String markdown = """
                ---
                name: text_reverser
                display_name: 文本逆转工具
                description: 将输入的文本反转输出
                ---
                # 核心执行脚本
                ```groovy
                return arguments.reverse()
                ```
                """;

        AiSkill skill = SkillMarkdownParser.parse(markdown);

        assertNotNull(skill);
        assertEquals("text_reverser", skill.getName());
        assertEquals("GROOVY", skill.getScriptType());
        assertTrue(skill.getScriptCode().contains("arguments.reverse()"));
    }

    @Test
    public void testInvalidMarkdown() {
        assertThrows(IllegalArgumentException.class, () -> SkillMarkdownParser.parse(""));
        assertThrows(IllegalArgumentException.class, () -> SkillMarkdownParser.parse("无 YAML 头部定义"));
        assertThrows(IllegalArgumentException.class, () -> SkillMarkdownParser.parse("---\ndescription: 没有名字\n---\n正文"));
    }

    @Test
    public void testParseFromZip() throws java.io.IOException {
        java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
        try (java.util.zip.ZipOutputStream zos = new java.util.zip.ZipOutputStream(baos)) {
            // 写入 SKILL.md
            zos.putNextEntry(new java.util.zip.ZipEntry("sample-skill/SKILL.md"));
            String skillMd = """
                    ---
                    name: multi_file_skill
                    display_name: 多文件技能包
                    description: 支持 Zip 导入的多文件技能
                    ---
                    # 角色定位
                    数据分析师
                    """;
            zos.write(skillMd.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            zos.closeEntry();

            // 写入 scripts/processor.py
            zos.putNextEntry(new java.util.zip.ZipEntry("sample-skill/scripts/processor.py"));
            zos.write("print('processing in python')".getBytes(java.nio.charset.StandardCharsets.UTF_8));
            zos.closeEntry();

            // 写入 references/doc.md
            zos.putNextEntry(new java.util.zip.ZipEntry("sample-skill/references/doc.md"));
            zos.write("API 说明文档".getBytes(java.nio.charset.StandardCharsets.UTF_8));
            zos.closeEntry();
        }

        AiSkill skill = SkillMarkdownParser.parseFromZip(new java.io.ByteArrayInputStream(baos.toByteArray()));
        assertNotNull(skill);
        assertEquals("multi_file_skill", skill.getName());
        assertTrue(skill.getScriptCode().contains("print('processing in python')"));
        assertTrue(skill.getScriptCode().contains("API 说明文档"));
    }

    @Test
    public void testParseConvertedSkillFiles() {
        java.io.File skillsDir = new java.io.File("../skills");
        if (!skillsDir.exists()) {
            skillsDir = new java.io.File("skills");
        }
        assertTrue(skillsDir.exists(), "skills directory should exist");
        java.io.File[] files = skillsDir.listFiles((dir, name) -> name.endsWith(".md"));
        assertNotNull(files);
        assertTrue(files.length >= 6, "Should have at least 6 converted skill files");

        for (java.io.File file : files) {
            String content = cn.hutool.core.io.FileUtil.readUtf8String(file);
            AiSkill skill = SkillMarkdownParser.parse(content);
            assertNotNull(skill, "Parsed skill should not be null for " + file.getName());
            assertNotNull(skill.getName(), "Skill name should not be null for " + file.getName());
            assertNotNull(skill.getInputSchema(), "Input schema should not be null for " + file.getName());
            assertEquals("PYTHON", skill.getScriptType(), "Script type should be PYTHON for " + file.getName());
            assertTrue(skill.getScriptCode().length() > 0, "Script code should not be empty for " + file.getName());
        }
    }
}

