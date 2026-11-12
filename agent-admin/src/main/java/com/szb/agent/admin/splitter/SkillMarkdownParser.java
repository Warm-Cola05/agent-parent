package com.szb.agent.admin.splitter;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.szb.agent.admin.domain.AiSkill;
import org.yaml.snakeyaml.Yaml;

import java.util.Collection;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * SKILL.md 标准化文档解析器
 * 用于解析包含 YAML Frontmatter 元数据与 Markdown SOP 正文的技能文档并转化为 AiSkill 实体
 */
public class SkillMarkdownParser {

    private static final Pattern FRONTMATTER_PATTERN = Pattern.compile("^---\\r?\\n(.*?)\\r?\\n---", Pattern.DOTALL);

    private static final String DEFAULT_INPUT_SCHEMA = """
            {"type":"object","properties":{"input":{"type":"string","description":"用户输入的原始文本、参数或业务上下文"}},"required":["input"]}
            """.trim();

    /**
     * 将标准化 SKILL.md 内容解析为 AiSkill 实体对象
     *
     * @param markdownContent 原始 Markdown 文本内容
     * @return 解析后的 AiSkill 对象
     */
    public static AiSkill parse(String markdownContent) {
        if (StrUtil.isBlank(markdownContent)) {
            throw new IllegalArgumentException("SKILL.md 内容不能为空");
        }

        Matcher matcher = FRONTMATTER_PATTERN.matcher(markdownContent.trim());
        if (!matcher.find()) {
            throw new IllegalArgumentException("SKILL.md 缺少头部 YAML Frontmatter 元数据定义 (必须以 --- 包裹)");
        }

        // 1. 解析头部 YAML 元数据
        String yamlPart = matcher.group(1);
        Yaml yaml = new Yaml();
        Map<String, Object> metadata;
        try {
            metadata = yaml.load(yamlPart);
        } catch (Exception e) {
            throw new IllegalArgumentException("SKILL.md 头部 YAML 语法格式错误: " + e.getMessage(), e);
        }

        if (CollUtil.isEmpty(metadata)) {
            throw new IllegalArgumentException("SKILL.md 头部元数据不能为空");
        }

        String name = (String) metadata.get("name");
        if (StrUtil.isBlank(name)) {
            throw new IllegalArgumentException("SKILL.md 头部元数据缺少必须属性: name (技能唯一标识)");
        }

        String displayName = (String) metadata.getOrDefault("display_name", metadata.get("displayName"));
        if (StrUtil.isBlank(displayName)) {
            displayName = name;
        }

        String description = (String) metadata.get("description");
        if (StrUtil.isBlank(description)) {
            description = displayName;
        }

        String scriptType = (String) metadata.getOrDefault("script_type", metadata.get("scriptType"));
        String inputSchema = (String) metadata.getOrDefault("input_schema", metadata.get("inputSchema"));
        if (StrUtil.isBlank(inputSchema)) {
            inputSchema = DEFAULT_INPUT_SCHEMA;
        }

        // 2. 提取正文 Markdown SOP 指令
        String markdownBody = markdownContent.trim().substring(matcher.end()).trim();

        // 提取约束规则并注入到正文顶部（若存在）
        Object constraintsObj = metadata.get("constraints");
        StringBuilder finalScriptCode = new StringBuilder();
        if (constraintsObj != null) {
            finalScriptCode.append("【核心约束与红线规则】：\n");
            if (constraintsObj instanceof Collection<?> collection) {
                for (Object item : collection) {
                    finalScriptCode.append("- ").append(item).append("\n");
                }
            } else {
                finalScriptCode.append(constraintsObj).append("\n");
            }
            finalScriptCode.append("\n");
        }
        finalScriptCode.append(markdownBody);

        // 3. 自动判断脚本类型
        if (StrUtil.isBlank(scriptType)) {
            // 检查正文中是否明确包含了 ```groovy 代码块
            if (markdownBody.contains("```groovy")) {
                scriptType = "GROOVY";
            } else if (markdownBody.contains("```javascript") || markdownBody.contains("```js")) {
                scriptType = "JAVASCRIPT";
            } else if (markdownBody.contains("```python")) {
                scriptType = "PYTHON";
            } else {
                // 纯文本业务规范 / SOP 提示词技能
                scriptType = "SOP";
            }
        }

        // 4. 构建并返回 AiSkill 实体
        return AiSkill.builder()
                .name(name.trim())
                .displayName(displayName.trim())
                .description(description.trim())
                .scriptType(scriptType.trim().toUpperCase())
                .scriptCode(finalScriptCode.toString().trim())
                .inputSchema(inputSchema.trim())
                .status(0) // 默认启用状态 (CommonStatusEnum.ENABLE)
                .build();
    }

    /**
     * 将 Zip 归档格式的多文件 Skill 包解析为 AiSkill 实体
     * 自动提取根目录或子目录下的 SKILL.md，并将 scripts/ 目录脚本与 references/ 静态资源整合入实体
     *
     * @param zipInputStream Zip 文件输入流
     * @return 解析后的 AiSkill 实体
     */
    public static AiSkill parseFromZip(java.io.InputStream zipInputStream) {
        if (zipInputStream == null) {
            throw new IllegalArgumentException("Zip 输入流不能为空");
        }
        try {
            java.util.zip.ZipInputStream zis = new java.util.zip.ZipInputStream(zipInputStream, java.nio.charset.StandardCharsets.UTF_8);
            java.util.zip.ZipEntry entry;
            String skillMdContent = null;
            java.util.Map<String, String> scriptFiles = new java.util.LinkedHashMap<>();
            java.util.Map<String, String> referenceFiles = new java.util.LinkedHashMap<>();

            while ((entry = zis.getNextEntry()) != null) {
                if (entry.isDirectory()) {
                    continue;
                }
                String entryName = entry.getName().replace("\\", "/");
                // 忽略系统隐藏文件
                if (entryName.contains("__MACOSX") || entryName.endsWith(".DS_Store")) {
                    continue;
                }

                byte[] bytes = zis.readAllBytes();
                String fileContent = new String(bytes, java.nio.charset.StandardCharsets.UTF_8);

                if (entryName.toLowerCase().endsWith("skill.md")) {
                    skillMdContent = fileContent;
                } else if (entryName.contains("scripts/")) {
                    scriptFiles.put(entryName, fileContent);
                } else if (entryName.contains("references/")) {
                    referenceFiles.put(entryName, fileContent);
                }
            }

            if (StrUtil.isBlank(skillMdContent)) {
                throw new IllegalArgumentException("Zip 技能包中未找到核心元数据文件 SKILL.md");
            }

            // 1. 解析基础元数据与正文
            AiSkill skill = parse(skillMdContent);

            // 2. 提取 scripts/ 独立脚本
            if (!scriptFiles.isEmpty()) {
                StringBuilder scriptsBuilder = new StringBuilder();
                String detectedType = null;
                for (Map.Entry<String, String> scriptEntry : scriptFiles.entrySet()) {
                    String sName = scriptEntry.getKey().toLowerCase();
                    if (sName.endsWith(".py")) {
                        detectedType = "PYTHON";
                    } else if (sName.endsWith(".groovy")) {
                        detectedType = "GROOVY";
                    } else if (sName.endsWith(".js")) {
                        detectedType = "JAVASCRIPT";
                    }
                    scriptsBuilder.append(scriptEntry.getValue()).append("\n");
                }
                if (detectedType != null) {
                    skill.setScriptType(detectedType);
                }
                if (!scriptsBuilder.isEmpty()) {
                    skill.setScriptCode(scriptsBuilder.toString().trim());
                }
            }

            // 3. 提取 references/ 静态参考资料并挂载入上下文
            if (!referenceFiles.isEmpty()) {
                StringBuilder refBuilder = new StringBuilder();
                refBuilder.append("\n\n### 静态参考资料 (References):\n");
                for (Map.Entry<String, String> refEntry : referenceFiles.entrySet()) {
                    refBuilder.append("#### [").append(refEntry.getKey()).append("]\n")
                            .append(refEntry.getValue()).append("\n");
                }
                skill.setScriptCode(skill.getScriptCode() + refBuilder.toString());
            }

            return skill;
        } catch (Exception e) {
            throw new IllegalArgumentException("解析 Zip 技能包发生异常: " + e.getMessage(), e);
        }
    }
}

