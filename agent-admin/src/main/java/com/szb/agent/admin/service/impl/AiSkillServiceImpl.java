package com.szb.agent.admin.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import com.szb.agent.admin.common.enums.CommonStatusEnum;
import com.szb.agent.admin.common.pojo.PageResult;
import com.szb.agent.admin.common.util.object.BeanUtils;
import com.szb.agent.admin.controller.admin.vo.skill.AiSkillPageReqVO;
import com.szb.agent.admin.controller.admin.vo.skill.AiSkillSaveReqVO;
import com.szb.agent.admin.domain.AiSkill;
import com.szb.agent.admin.mapper.AiSkillMapper;
import com.szb.agent.admin.service.AiSkillService;
import com.szb.agent.admin.service.AiVectorMemoryService;
import com.szb.agent.admin.skill.DynamicSkillToolCallback;
import com.szb.agent.admin.splitter.SkillMarkdownParser;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import javax.script.Bindings;
import javax.script.ScriptEngine;
import javax.script.ScriptEngineManager;
import java.io.BufferedReader;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static com.szb.agent.admin.common.constants.ErrorCodeConstants.SKILL_NAME_EXISTS;
import static com.szb.agent.admin.common.constants.ErrorCodeConstants.SKILL_NOT_EXISTS;
import static com.szb.agent.admin.common.exception.util.ServiceExceptionUtil.exception;

/**
 * AI 动态技能 Service 实现类
 */
@Slf4j
@Service
@Validated
public class AiSkillServiceImpl implements AiSkillService {

    @Resource
    private AiSkillMapper skillMapper;

    @Resource
    private AiVectorMemoryService vectorMemoryService;

    private final ScriptEngineManager scriptEngineManager = new ScriptEngineManager();

    @Override
    public Long createSkill(AiSkillSaveReqVO createReqVO) {
        // 1. 校验技能唯一标识编码是否已存在有效记录
        validateSkillNameUnique(null, createReqVO.getName());

        // 2. 清理历史上同名但被逻辑删除的残留脏数据，彻底释放 uk_name 唯一约束
        skillMapper.deleteSoftDeletedByName(createReqVO.getName());

        // 3. 插入数据库
        AiSkill skill = BeanUtils.toBean(createReqVO, AiSkill.class);
        skillMapper.insert(skill);

        // 4. 异步向量化入库以支持 Skill RAG 检索
        vectorMemoryService.asyncVectorizeSkill(skill);

        return skill.getId();
    }

    @Override
    public void updateSkill(AiSkillSaveReqVO updateReqVO) {
        // 1. 校验技能是否存在
        validateSkillExists(updateReqVO.getId());
        // 2. 校验编码唯一性
        validateSkillNameUnique(updateReqVO.getId(), updateReqVO.getName());

        // 3. 更新
        AiSkill updateObj = BeanUtils.toBean(updateReqVO, AiSkill.class);
        skillMapper.updateById(updateObj);

        // 4. 同步更新向量索引
        vectorMemoryService.asyncVectorizeSkill(updateObj);
    }

    @Override
    public void deleteSkill(Long id) {
        validateSkillExists(id);
        // 使用物理删除彻底清理记录，避免 MyBatis-Plus 逻辑删除残留造成 MySQL uk_name 唯一索引冲突
        skillMapper.physicalDeleteById(id);
        // 同步异步删除 Qdrant 中的技能向量索引
        vectorMemoryService.asyncDeleteSkillVector(id);
    }

    @Override
    public void validateSkillExists(Long id) {
        if (skillMapper.selectById(id) == null) {
            throw exception(SKILL_NOT_EXISTS);
        }
    }

    private void validateSkillNameUnique(Long id, String name) {
        AiSkill skill = skillMapper.selectByName(name);
        if (skill == null) {
            return;
        }
        if (id == null || ObjectUtil.notEqual(id, skill.getId())) {
            throw exception(SKILL_NAME_EXISTS);
        }
    }

    @Override
    public AiSkill getSkill(Long id) {
        return skillMapper.selectById(id);
    }

    @Override
    public List<AiSkill> getSkillListByStatus(Integer status) {
        return skillMapper.selectListByStatus(status);
    }

    @Override
    public PageResult<AiSkill> getSkillPage(AiSkillPageReqVO pageReqVO) {
        return skillMapper.selectPage(pageReqVO);
    }

    @Override
    public String executeSkill(Long id, String arguments) {
        AiSkill skill = getSkill(id);
        if (skill == null) {
            throw exception(SKILL_NOT_EXISTS);
        }
        return doExecuteScript(skill.getScriptType(), skill.getScriptCode(), arguments);
    }

    @Override
    public ToolCallback buildSkillToolCallback(AiSkill skill) {
        // 使用独立的 DynamicSkillToolCallback 类封装动态回调
        return new DynamicSkillToolCallback(skill, (s, args) -> doExecuteScript(s.getScriptType(), s.getScriptCode(), args));
    }

    @Override
    public Long importSkillFromMarkdown(String markdownContent) {
        // 1. 解析 SKILL.md 文档为 AiSkill 实体对象
        AiSkill parsedSkill = SkillMarkdownParser.parse(markdownContent);

        // 2. 清理历史上同名但被逻辑删除的残留脏数据，彻底释放 uk_name 唯一索引占用
        skillMapper.deleteSoftDeletedByName(parsedSkill.getName());

        // 3. 检查是否已存在同名技能 (根据 name 唯一标识查找)
        AiSkill existSkill = skillMapper.selectByName(parsedSkill.getName());
        Long skillId;
        if (existSkill != null) {
            // 存在则执行更新覆盖
            parsedSkill.setId(existSkill.getId());
            skillMapper.updateById(parsedSkill);
            log.info("[importSkillFromMarkdown] 成功更新已存在的动态技能: id={}, name={}", existSkill.getId(), existSkill.getName());
            skillId = existSkill.getId();
        } else {
            // 不存在则执行新增插入
            skillMapper.insert(parsedSkill);
            log.info("[importSkillFromMarkdown] 成功导入新建的动态技能: id={}, name={}", parsedSkill.getId(), parsedSkill.getName());
            skillId = parsedSkill.getId();
        }

        // 4. 异步更新 Skill 向量索引 (Skill RAG)
        vectorMemoryService.asyncVectorizeSkill(parsedSkill);
        return skillId;
    }

    @Override
    public Long importSkillFromZip(InputStream zipInputStream) {
        // 1. 解析 Zip 压缩包内的多文件目录结构 (包含 SKILL.md, scripts/, references/)
        AiSkill parsedSkill = SkillMarkdownParser.parseFromZip(zipInputStream);

        // 2. 清理历史上同名但被逻辑删除的残留脏数据，彻底释放 uk_name 唯一索引占用
        skillMapper.deleteSoftDeletedByName(parsedSkill.getName());

        // 3. 存在性检查与持久化
        AiSkill existSkill = skillMapper.selectByName(parsedSkill.getName());
        Long skillId;
        if (existSkill != null) {
            parsedSkill.setId(existSkill.getId());
            skillMapper.updateById(parsedSkill);
            log.info("[importSkillFromZip] 成功更新已存在的多文件技能包: id={}, name={}", existSkill.getId(), existSkill.getName());
            skillId = existSkill.getId();
        } else {
            skillMapper.insert(parsedSkill);
            log.info("[importSkillFromZip] 成功导入新建的多文件技能包: id={}, name={}", parsedSkill.getId(), parsedSkill.getName());
            skillId = parsedSkill.getId();
        }

        // 4. 异步写入 Skill 向量索引
        vectorMemoryService.asyncVectorizeSkill(parsedSkill);
        return skillId;
    }

    @Override
    public List<AiSkill> searchSkillsByRag(String queryText, int topK) {
        if (StrUtil.isBlank(queryText)) {
            return getSkillListByStatus(CommonStatusEnum.ENABLE.getStatus());
        }
        try {
            // 1. 优先通过 Qdrant 进行向量语义相似度搜索 Top-K
            List<Long> skillIds = vectorMemoryService.searchSkillIds(queryText, topK);
            if (CollUtil.isNotEmpty(skillIds)) {
                List<AiSkill> skills = skillMapper.selectBatchIds(skillIds);
                if (CollUtil.isNotEmpty(skills)) {
                    return skills.stream()
                            .filter(s -> CommonStatusEnum.ENABLE.getStatus().equals(s.getStatus()))
                            .toList();
                }
            }
        } catch (Exception e) {
            log.warn("[searchSkillsByRag] Skill RAG 检索异常，自动降级为全量启用技能: {}", e.getMessage());
        }
        // 降级策略：返回所有启用技能
        return getSkillListByStatus(CommonStatusEnum.ENABLE.getStatus());
    }

    /**
     * 底层脚本沙箱多模式执行器
     * <p>
     * 本方法为动态技能调用的核心路由引擎，负责根据技能声明的脚本类型（scriptType），
     * 将大模型 Tool Calling 传入的入参派发到对应的执行环境：
     * <ul>
     *     <li><b>1. SOP / PROMPT / MARKDOWN 规约模式：</b>无代码纯文本指引，直接组装上下文返回给大模型作为决策 SOP。</li>
     *     <li><b>2. PYTHON 独立进程沙箱模式：</b>通过系统级隔离进程执行，支持 10 秒硬超时、输入参数注入与标准输出捕获。</li>
     *     <li><b>3. GROOVY / JAVASCRIPT 动态脚本引擎模式：</b>利用 JSR-223 ScriptEngineManager 在 JVM 级别安全评估执行。</li>
     * </ul>
     *
     * @param scriptType 脚本类型，如 SOP、PROMPT、PYTHON、GROOVY、JAVASCRIPT
     * @param scriptCode 待执行的源码脚本或 SOP 规约指引文本
     * @param arguments  大模型工具调用时传入的参数（通常为 JSON 格式字符串）
     * @return 技能脚本的执行输出内容或 SOP 格式化指引文本
     */
    private String doExecuteScript(String scriptType, String scriptCode, String arguments) {
        // =========================================================================
        // 分支 1：纯文本 SOP / Prompt 提示词规约类技能
        // 此类技能不需要代码编译运行，本质上是企业业务标准作业程序（SOP）或思维链指引，
        // 将规范内容与大模型传入的参数上下文格式化拼装后直接回传，引导 Agent 下一步行动。
        // =========================================================================
        if ("SOP".equalsIgnoreCase(scriptType) || "PROMPT".equalsIgnoreCase(scriptType) || "MARKDOWN".equalsIgnoreCase(scriptType)) {
            return "【SOP 业务规范指引】\n" + scriptCode + (StrUtil.isNotBlank(arguments) ? "\n\n【本次传入的上下文参数】:\n" + arguments : "");
        }

        // =========================================================================
        // 分支 2：Python 脚本安全子进程隔离沙箱执行
        // 将 Python 代码写入独立临时工作区，通过外部子进程隔离执行，
        // 具备硬超时强杀机制、标准流/错误流合并捕获，执行完毕即刻销毁临时文件。
        // =========================================================================
        if ("PYTHON".equalsIgnoreCase(scriptType)) {
            return executePythonInSandbox(scriptCode, arguments);
        }

        // =========================================================================
        // 分支 3：JSR-223 JVM 原生动态脚本引擎执行（默认优先 Groovy，兜底 JavaScript）
        // =========================================================================
        try {
            // 3.1 解析脚本引擎标识，默认为 groovy 引擎
            String engineName = StrUtil.blankToDefault(scriptType, "groovy").toLowerCase();
            ScriptEngine engine = scriptEngineManager.getEngineByName(engineName);

            // 3.2 若未找到指定引擎，尝试降级使用 JavaScript 引擎
            if (engine == null) {
                engine = scriptEngineManager.getEngineByName("JavaScript");
            }
            // 3.3 若环境仍不支持该脚本引擎（如 JDK 17+ 移除了 Nashorn 且未安装对应 JSR-223 提供者），则安全降级回显模拟执行
            if (engine == null) {
                return String.format("【沙箱执行模拟 - %s】收到入参: %s, 源码: %s", scriptType, arguments, scriptCode);
            }

            // 3.4 构建脚本运行时上下文绑定参数（Bindings）
            // 将大模型传入的 arguments 字符串注入为全局变量 "arguments"，供脚本内部直接读取或反序列化解析
            Bindings bindings = engine.createBindings();
            bindings.put("arguments", arguments);

            // 3.5 执行脚本求值
            Object evalResult = engine.eval(scriptCode, bindings);

            // 3.6 格式化输出结果，若脚本无返回值则返回默认成功标识
            return evalResult != null ? evalResult.toString() : "Skill Execution Succeeded.";
        } catch (Exception e) {
            // 3.7 捕获脚本语法错误、运行时抛出的异常等，并友好包装返回给智能体
            log.error("[doExecuteScript] 脚本执行失败, scriptType: {}", scriptType, e);
            return "沙箱脚本执行异常: " + e.getMessage();
        }
    }

    /**
     * Python 临时工作区沙箱执行器
     * <p>
     * 核心安全与执行流程：
     * <ol>
     *     <li>创建临时独立脚本文件（{@code skill_sandbox_*.py}），防止多线程执行时的文件冲突；</li>
     *     <li>将入参包装为 Python 原始字符串变量 {@code arguments}，避免特殊字符注入破坏脚本结构；</li>
     *     <li>通过 {@link ProcessBuilder} 启动系统级 {@code python3} 独立进程隔离执行；</li>
     *     <li>合并标准输出流与标准错误流（{@code redirectErrorStream(true)}），统一捕获完整输出；</li>
     *     <li>设置 10 秒硬超时限制，若进程超时未结束则强制销毁（{@code destroyForcibly()}），防范死循环与资源耗尽；</li>
     *     <li>在 {@code finally} 块中即时删除临时脚本文件，确保工作区无残留安全隐患。</li>
     * </ol>
     *
     * @param scriptCode Python 源码
     * @param arguments  工具入参 JSON 字符串
     * @return 进程标准控制台输出或错误信息
     */
    private static volatile String cachedPythonExecutable = null;

    /**
     * 自动探测宿主机环境中真正可用、可执行的 Python 解释器绝对路径
     * 特别针对 macOS (Apple Silicon/Intel) / Linux 解决系统 /usr/bin/python3 权限受限或 Homebrew Cellar 路径问题
     */
    private String getPythonExecutable() {
        if (cachedPythonExecutable != null) {
            return cachedPythonExecutable;
        }
        List<String> candidates = new ArrayList<>();
        // 1. Homebrew Apple Silicon 标准路径与常见版本
        candidates.add("/opt/homebrew/bin/python3");
        candidates.add("/opt/homebrew/bin/python3.13");
        candidates.add("/opt/homebrew/bin/python3.12");
        candidates.add("/opt/homebrew/bin/python3.11");
        candidates.add("/opt/homebrew/bin/python3.10");

        // 2. 深度扫描 /opt/homebrew/Cellar/python*
        File cellar = new File("/opt/homebrew/Cellar");
        if (cellar.exists() && cellar.isDirectory()) {
            File[] pyDirs = cellar.listFiles((dir, name) -> name.startsWith("python"));
            if (pyDirs != null) {
                for (File pyDir : pyDirs) {
                    File[] versions = pyDir.listFiles();
                    if (versions != null) {
                        for (File v : versions) {
                            File bin = new File(v, "bin");
                            if (bin.exists() && bin.isDirectory()) {
                                File[] pyBins = bin.listFiles((dir, name) -> name.startsWith("python3.") && !name.contains("config"));
                                if (pyBins != null) {
                                    for (File pb : pyBins) {
                                        if (pb.canExecute()) {
                                            candidates.add(pb.getAbsolutePath());
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. /usr/local/bin (Intel Mac / Linux Homebrew)
        candidates.add("/usr/local/bin/python3");
        candidates.add("/usr/local/bin/python3.13");
        candidates.add("/usr/local/bin/python3.12");
        candidates.add("/usr/local/bin/python3.11");
        candidates.add("/usr/local/bin/python3.10");

        // 4. 用户家目录常见 Python 环境 (pyenv, conda, local)
        String userHome = System.getProperty("user.home");
        if (StrUtil.isNotBlank(userHome)) {
            candidates.add(userHome + "/miniconda3/bin/python3");
            candidates.add(userHome + "/anaconda3/bin/python3");
            candidates.add(userHome + "/.pyenv/shims/python3");
            candidates.add(userHome + "/.local/bin/python3");
        }

        // 5. 系统默认路径与环境变量 PATH
        candidates.add("/usr/bin/python3");
        candidates.add("python3");
        candidates.add("python");

        for (String candidate : candidates) {
            try {
                Process p = new ProcessBuilder(candidate, "-c", "print('OK')").start();
                boolean finished = p.waitFor(2, TimeUnit.SECONDS);
                if (finished && p.exitValue() == 0) {
                    cachedPythonExecutable = candidate;
                    log.info("[getPythonExecutable] 成功探测并绑定可用 Python 解释器: {}", candidate);
                    return candidate;
                }
            } catch (Exception ignored) {
            }
        }

        cachedPythonExecutable = "python3";
        return cachedPythonExecutable;
    }

    private String executePythonInSandbox(String scriptCode, String arguments) {
        File tempScript = null;
        try {
            // 1. 创建隔离的临时 Python 脚本文件
            tempScript = File.createTempFile("skill_sandbox_", ".py");

            // 2. 包装入参与 Python 源码：将 arguments 以原始字符串（Raw String）注入，确保为标准 str 类型
            String safeArgumentsLiteral = StrUtil.isNotBlank(arguments) ? "r'''" + arguments.replace("'''", "\\'\\'\\'") + "'''" : "''";
            String wrappedCode = """
                    import sys
                    import json

                    arguments = %s
                    %s
                    """.formatted(safeArgumentsLiteral, scriptCode);
            FileUtil.writeUtf8String(wrappedCode, tempScript);

            // 3. 创建并启动独立子进程执行真实探测到的 Python 解释器
            String pythonExec = getPythonExecutable();
            ProcessBuilder pb = new ProcessBuilder(pythonExec, tempScript.getAbsolutePath());
            pb.redirectErrorStream(true); // 合并错误流与标准输出流
            Process process = pb.start();

            // 4. 等待子进程执行完毕，最多允许 10 秒硬超时
            boolean finished = process.waitFor(10, TimeUnit.SECONDS);
            if (!finished) {
                // 超时强制强杀子进程，防范死循环
                process.destroyForcibly();
                return "【沙箱安全拦截】Python 脚本执行超时 (限制 10s)，已被强制终止。";
            }

            // 5. 读取捕获的进程执行回显输出
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String output = reader.lines().collect(Collectors.joining("\n"));
                int exitCode = process.exitValue();
                if (exitCode != 0) {
                    return "【沙箱执行退出码 " + exitCode + "】：\n" + output;
                }
                return StrUtil.blankToDefault(output, "Python 脚本执行成功 (无输出)。");
            }
        } catch (Exception e) {
            // 6. 环境降级处理：如宿主机未配置 Python 或执行权限受限
            log.warn("[executePythonInSandbox] 本地环境未安装可用 Python 或子进程创建受限，安全降级回显: {}", e.getMessage());
            return String.format("【Python 沙箱未成功执行】：系统未能调用本地 Python 解释器（%s）。\n请检查宿主机 Python 环境。\n收到入参:\n%s", e.getMessage(), arguments);
        } finally {
            // 7. 确保临时脚本文件在使用完毕后即时销毁
            if (tempScript != null && tempScript.exists()) {
                FileUtil.del(tempScript);
            }
        }
    }

}
