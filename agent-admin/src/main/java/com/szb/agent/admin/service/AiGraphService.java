package com.szb.agent.admin.service;

import com.szb.agent.admin.common.pojo.PageResult;
import com.szb.agent.admin.controller.admin.vo.graph.*;
import com.szb.agent.admin.domain.AiGraphCheckpoint;
import com.szb.agent.admin.domain.AiGraphExecution;
import com.szb.agent.admin.domain.AiGraphTemplate;

import java.util.List;

/**
 * 智能体有环工作流 Service 接口
 */
public interface AiGraphService {

    /**
     * 创建工作流模版
     */
    Long createGraphTemplate(AiGraphTemplateSaveReqVO createReqVO);

    /**
     * 更新工作流模版
     */
    void updateGraphTemplate(AiGraphTemplateSaveReqVO updateReqVO);

    /**
     * 删除工作流模版
     */
    void deleteGraphTemplate(Long id);

    /**
     * 获得工作流模版
     */
    AiGraphTemplate getGraphTemplate(Long id);

    /**
     * 分页获得工作流模版
     */
    PageResult<AiGraphTemplate> getGraphTemplatePage(AiGraphTemplatePageReqVO pageReqVO);

    /**
     * 获得所有工作流模版列表 (下拉选择)
     */
    List<AiGraphTemplate> getGraphTemplateList();

    /**
     * 保存工作流画布详情 (批量增删改节点和连线)
     */
    void saveGraphDetails(AiGraphDetailSaveReqVO saveReqVO);

    /**
     * 获得整个工作流画布详情
     */
    AiGraphDetailRespVO getGraphDetail(Long graphId);

    /**
     * 分页获得工作流执行实例
     */
    PageResult<AiGraphExecution> getExecutionPage(AiGraphExecutionPageReqVO pageReqVO);

    /**
     * 获得工作流执行实例
     */
    AiGraphExecution getExecution(Long id);

    /**
     * 获得某个工作流实例的执行轨迹历史 (检查点快照列表)
     */
    java.util.List<AiGraphCheckpoint> getCheckpointList(Long executionId);

    /**
     * 触发并启动工作流执行
     * @param triggerReqVO 启动请求参数
     * @param userId 触发用户 ID
     * @return 运行实例 ID
     */
    Long triggerExecution(AiGraphExecutionTriggerReqVO triggerReqVO, Long userId);

    /**
     * 单步执行驱动工作流流转一次
     * @param executionId 运行实例 ID
     * @return 最新的运行实例状态
     */
    AiGraphExecution stepExecution(Long executionId);
}

