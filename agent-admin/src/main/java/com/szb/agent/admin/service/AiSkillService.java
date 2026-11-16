package com.szb.agent.admin.service;

import com.szb.agent.admin.common.pojo.PageResult;
import com.szb.agent.admin.controller.admin.vo.skill.AiSkillPageReqVO;
import com.szb.agent.admin.controller.admin.vo.skill.AiSkillSaveReqVO;
import com.szb.agent.admin.domain.AiSkill;
import org.springframework.ai.tool.ToolCallback;

import java.util.List;

/**
 * AI 动态技能 Service 接口
 */
public interface AiSkillService {

    /**
     * 创建技能
     */
    Long createSkill(AiSkillSaveReqVO createReqVO);

    /**
     * 更新技能
     */
    void updateSkill(AiSkillSaveReqVO updateReqVO);

    /**
     * 删除技能
     */
    void deleteSkill(Long id);

    /**
     * 校验技能是否存在
     */
    void validateSkillExists(Long id);

    /**
     * 获得技能
     */
    AiSkill getSkill(Long id);

    /**
     * 获得技能列表
     */
    List<AiSkill> getSkillListByStatus(Integer status);

    /**
     * 分页查询技能
     */
    PageResult<AiSkill> getSkillPage(AiSkillPageReqVO pageReqVO);

    /**
     * 动态执行技能
     *
     * @param id        技能 ID
     * @param arguments 参数 JSON 字符串
     * @return 执行结果
     */
    String executeSkill(Long id, String arguments);

    /**
     * 将 AiSkill 转换为 Spring AI 工具回调 ToolCallback
     *
     * @param skill 技能实体
     * @return Spring AI ToolCallback
     */
    ToolCallback buildSkillToolCallback(AiSkill skill);

    /**
     * 解析 SKILL.md 文档内容并自动导入入库
     *
     * @param markdownContent SKILL.md 格式的文本
     * @return 导入或更新后的技能 ID
     */
    Long importSkillFromMarkdown(String markdownContent);

    /**
     * 解析 Zip 压缩包多文件技能包并自动导入入库
     *
     * @param zipInputStream Zip 压缩包输入流
     * @return 导入或更新后的技能 ID
     */
    Long importSkillFromZip(java.io.InputStream zipInputStream);

    /**
     * 基于 Skill RAG 语义向量检索相关技能
     *
     * @param queryText 搜索文本
     * @param topK      最多返回的候选技能数量
     * @return 匹配的技能实体列表
     */
    List<AiSkill> searchSkillsByRag(String queryText, int topK);

}

