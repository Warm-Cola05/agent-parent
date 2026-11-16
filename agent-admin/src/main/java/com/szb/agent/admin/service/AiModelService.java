package com.szb.agent.admin.service;

import com.szb.agent.admin.common.pojo.PageResult;
import com.szb.agent.admin.controller.admin.vo.AiModelPageReqVO;
import com.szb.agent.admin.controller.admin.vo.AiModelSaveReqVO;
import com.szb.agent.admin.domain.AiModel;
import jakarta.annotation.Nullable;
import jakarta.validation.Valid;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.vectorstore.VectorStore;

import java.util.List;
import java.util.Map;

/**
 * AI 模型 Service 接口
 */
public interface AiModelService {

    /**
     * 创建模型
     *
     * @param createReqVO 创建信息
     * @return 编号
     */
    Long createModel(@Valid AiModelSaveReqVO createReqVO);

    /**
     * 更新模型
     *
     * @param updateReqVO 更新信息
     */
    void updateModel(@Valid AiModelSaveReqVO updateReqVO);

    /**
     * 删除模型
     *
     * @param id 编号
     */
    void deleteModel(Long id);

    /**
     * 获得模型
     *
     * @param id 编号
     * @return 模型
     */
    AiModel getModel(Long id);

    /**
     * 获得模型分页
     *
     * @param pageReqVO 分页查询
     * @return 模型分页
     */
    PageResult<AiModel> getModelPage(AiModelPageReqVO pageReqVO);

    /**
     * 校验模型是否可使用
     *
     * @param id 编号
     * @return 模型
     */
    AiModel validateModel(Long id);

    /**
     * 获得模型列表
     *
     * @param status   状态
     * @param type     类型
     * @param platform 平台，允许空
     * @return 模型列表
     */
    List<AiModel> getModelListByStatusAndType(Integer status, Integer type,
                                              @Nullable String platform);

    // ========== 与 Spring AI 集成 ==========

    /**
     * 获得 ChatModel 对象
     *
     * @param id 编号
     * @return ChatModel 对象
     */
    ChatModel getChatModel(Long id);

    /**
     * 获得 VectorStore 对象
     *
     * @param id             编号
     * @param metadataFields 元数据的定义
     * @return VectorStore 对象
     */
    VectorStore getOrCreateVectorStore(Long id, Map<String, Class<?>> metadataFields);

    /**
     * 获得 RerankModel 对象
     *
     * @param id 编号
     * @return RerankModel 对象
     */
    com.alibaba.cloud.ai.model.RerankModel getRerankModel(Long id);

}
