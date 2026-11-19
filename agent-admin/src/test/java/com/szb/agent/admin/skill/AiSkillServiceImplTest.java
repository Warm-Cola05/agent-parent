package com.szb.agent.admin.skill;

import com.szb.agent.admin.domain.AiSkill;
import com.szb.agent.admin.mapper.AiSkillMapper;
import com.szb.agent.admin.service.AiVectorMemoryService;
import com.szb.agent.admin.service.impl.AiSkillServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.tool.ToolCallback;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class AiSkillServiceImplTest {

    @Mock
    private AiSkillMapper skillMapper;

    @Mock
    private AiVectorMemoryService vectorMemoryService;

    @InjectMocks
    private AiSkillServiceImpl skillService;

    private AiSkill sampleSkill;

    @BeforeEach
    public void setUp() {
        sampleSkill = AiSkill.builder()
                .id(1L)
                .name("python_data_cleaner")
                .displayName("Python 数据清洗器")
                .description("清洗并转义输入的 JSON 数据字符串")
                .scriptType("GROOVY")
                .scriptCode("return 'Cleaned: ' + arguments")
                .inputSchema("{\"type\":\"object\",\"properties\":{\"data\":{\"type\":\"string\"}}}")
                .status(0)
                .build();
    }

    @Test
    public void testBuildSkillToolCallback() {
        ToolCallback callback = skillService.buildSkillToolCallback(sampleSkill);
        assertNotNull(callback);
        assertTrue(callback instanceof DynamicSkillToolCallback, "必须返回独立的 DynamicSkillToolCallback 实例");
        assertNotNull(callback.getToolDefinition());
        assertEquals("python_data_cleaner", callback.getToolDefinition().name());
        assertEquals("清洗并转义输入的 JSON 数据字符串", callback.getToolDefinition().description());
        assertTrue(callback.getToolDefinition().inputSchema().contains("data"));

        String result = callback.call("{\"data\":\"hello\"}");
        assertNotNull(result);
        assertTrue(result.contains("hello") || result.contains("Cleaned"));
    }

    @Test
    public void testExecuteSkill() {
        when(skillMapper.selectById(anyLong())).thenReturn(sampleSkill);
        String output = skillService.executeSkill(1L, "{\"test\":\"123\"}");
        assertNotNull(output);
    }

    @Test
    public void testExecutePythonSkill_safeSandboxFallback() {
        AiSkill pythonSkill = AiSkill.builder()
                .id(2L)
                .name("py_calculator")
                .displayName("Python 计算器")
                .description("计算公式")
                .scriptType("PYTHON")
                .scriptCode("print('RESULT: OK')")
                .status(0)
                .build();

        when(skillMapper.selectById(2L)).thenReturn(pythonSkill);
        String output = skillService.executeSkill(2L, "x=1");
        assertNotNull(output);
        assertTrue(output.contains("RESULT: OK") || output.contains("Python 沙箱执行"));
    }

    @Test
    public void testImportSkillFromZip() throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(baos)) {
            // 写入 SKILL.md
            zos.putNextEntry(new ZipEntry("SKILL.md"));
            String skillMd = """
                    ---
                    name: zip_archived_skill
                    display_name: 压缩包技能测试
                    description: 测试从多文件 Zip 包中导入技能
                    ---
                    # 角色
                    测试专家
                    """;
            zos.write(skillMd.getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();

            // 写入 scripts/main.py
            zos.putNextEntry(new ZipEntry("scripts/main.py"));
            zos.write("print('Hello Zip Skill')".getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
        }

        when(skillMapper.selectByName("zip_archived_skill")).thenReturn(null);
        when(skillMapper.insert(any(AiSkill.class))).thenAnswer(invocation -> {
            AiSkill skill = invocation.getArgument(0);
            skill.setId(99L);
            return 1;
        });

        Long skillId = skillService.importSkillFromZip(new ByteArrayInputStream(baos.toByteArray()));
        assertEquals(99L, skillId);
        verify(vectorMemoryService, times(1)).asyncVectorizeSkill(any(AiSkill.class));
    }

    @Test
    public void testSearchSkillsByRag() {
        when(vectorMemoryService.searchSkillIds("会议", 5)).thenReturn(List.of(1L));
        when(skillMapper.selectBatchIds(List.of(1L))).thenReturn(List.of(sampleSkill));

        List<AiSkill> skills = skillService.searchSkillsByRag("会议", 5);
        assertNotNull(skills);
        assertEquals(1, skills.size());
        assertEquals("python_data_cleaner", skills.get(0).getName());
    }

    @Test
    public void testDeleteSkill_deletesVector() {
        when(skillMapper.selectById(1L)).thenReturn(sampleSkill);
        when(skillMapper.physicalDeleteById(1L)).thenReturn(1);

        skillService.deleteSkill(1L);

        verify(skillMapper, times(1)).physicalDeleteById(1L);
        verify(vectorMemoryService, times(1)).asyncDeleteSkillVector(1L);
    }

    @Test
    public void testUpdateSkill_updatesVector() {
        when(skillMapper.selectById(1L)).thenReturn(sampleSkill);
        when(skillMapper.selectByName(sampleSkill.getName())).thenReturn(sampleSkill);

        com.szb.agent.admin.controller.admin.vo.skill.AiSkillSaveReqVO reqVO =
                new com.szb.agent.admin.controller.admin.vo.skill.AiSkillSaveReqVO();
        reqVO.setId(1L);
        reqVO.setName("python_data_cleaner");
        reqVO.setDisplayName("更新名称");
        reqVO.setDescription("更新描述");
        reqVO.setScriptType("GROOVY");
        reqVO.setScriptCode("return 'ok'");
        reqVO.setStatus(0);

        skillService.updateSkill(reqVO);

        verify(skillMapper, times(1)).updateById(any(AiSkill.class));
        verify(vectorMemoryService, times(1)).asyncVectorizeSkill(any(AiSkill.class));
    }
}
