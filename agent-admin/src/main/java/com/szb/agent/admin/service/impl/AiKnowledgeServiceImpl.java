package com.szb.agent.admin.service.impl;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.ObjUtil;
import com.szb.agent.admin.common.pojo.PageResult;
import com.szb.agent.admin.common.util.object.BeanUtils;
import com.szb.agent.admin.controller.admin.vo.knowledge.AiKnowledgePageReqVO;
import com.szb.agent.admin.controller.admin.vo.knowledge.AiKnowledgeSaveReqVO;
import com.szb.agent.admin.domain.AiKnowledge;
import com.szb.agent.admin.domain.AiModel;
import com.szb.agent.admin.mapper.AiKnowledgeMapper;
import com.szb.agent.admin.service.AiKnowledgeDocumentService;
import com.szb.agent.admin.service.AiKnowledgeSegmentService;
import com.szb.agent.admin.service.AiKnowledgeService;
import com.szb.agent.admin.service.AiModelService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static com.szb.agent.admin.common.constants.ErrorCodeConstants.KNOWLEDGE_NOT_EXISTS;
import static com.szb.agent.admin.common.exception.util.ServiceExceptionUtil.exception;

/**
 * AI 知识库-基础信息 Service 实现类
 */
@Service
@Slf4j
public class AiKnowledgeServiceImpl implements AiKnowledgeService {
    @Resource
    private AiModelService modelService;

    @Resource
    private AiKnowledgeMapper knowledgeMapper;

    @Resource
    private AiKnowledgeSegmentService knowledgeSegmentService;

    @Resource
    private AiKnowledgeDocumentService knowledgeDocumentService;

    @Override
    public Long createKnowledge(AiKnowledgeSaveReqVO createReqVO) {
        //  调用 modelService 的 validateModel 方法来验证传入的嵌入模型 ID 并且获取对应的 AI 模型对象
        AiModel model = modelService.validateModel(createReqVO.getEmbeddingModelId());

        //  使用 BeanUtils 将保存请求参数转换为 AiKnowledge 实例对象，并通过链式调用设置编码与模型属性
        AiKnowledge knowledge = BeanUtils.toBean(createReqVO, AiKnowledge.class)
                //  使用 Hutool 的 IdUtil 生成雪花算法唯一 ID 字符串作为知识库的编码
                .setCode(IdUtil.getSnowflakeNextIdStr()) // 使用雪花算法生成业务唯一编码，防止数据库级别非空/默认值校验错误
                //  设置知识库对应的向量化/嵌入模型标识
                .setEmbeddingModel(model.getModel());
        //  调用 knowledgeMapper 的 insert 方法，将新建的知识库实体数据插入数据库中
        knowledgeMapper.insert(knowledge);
        //  返回新增知识库实体的数据库自增主键 ID
        return knowledge.getId();
    }

    @Override
    public void updateKnowledge(AiKnowledgeSaveReqVO updateReqVO) {
        //  调用 validateKnowledgeExists 方法校验当前待更新的知识库 ID 对应的记录是否存在，并获取旧的知识库实体对象
        AiKnowledge oldKnowledge = validateKnowledgeExists(updateReqVO.getId());
        //  调用 modelService 的 validateModel 方法验证待更新的嵌入模型 ID，并获取对应的 AI 模型对象
        AiModel model = modelService.validateModel(updateReqVO.getEmbeddingModelId());

        //  使用 BeanUtils 将更新请求参数转换为 AiKnowledge 实例对象，并通过链式调用设置模型属性
        AiKnowledge updateObj = BeanUtils.toBean(updateReqVO, AiKnowledge.class)
                //  从验证通过的模型配置中获取实际模型标志，并设置到待更新的知识库实体中
                .setEmbeddingModel(model.getModel());
        //  调用 knowledgeMapper 的 updateById 方法，根据主键 ID 更新数据库中的知识库记录
        knowledgeMapper.updateById(updateObj);

        //  使用 ObjUtil.notEqual 比较旧的嵌入模型 ID 与新的嵌入模型 ID 是否不一致
        if (ObjUtil.notEqual(oldKnowledge.getEmbeddingModelId(), updateReqVO.getEmbeddingModelId())) {
            //  如果模型发生了改变，则异步调用 knowledgeSegmentService 的 reindexByKnowledgeIdAsync 方法重新索引该知识库下的所有文档段落
            knowledgeSegmentService.reindexByKnowledgeIdAsync(updateReqVO.getId());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteKnowledge(Long id) {
        //  调用 validateKnowledgeExists 方法校验待删除的知识库在数据库中是否存在
        validateKnowledgeExists(id);

        //  调用 knowledgeDocumentService 的 deleteKnowledgeDocumentByKnowledgeId 方法，级联删除该知识库下的所有文档及段落数据
        knowledgeDocumentService.deleteKnowledgeDocumentByKnowledgeId(id);

        //  调用 knowledgeMapper 的 deleteById 方法，在最后根据主键 ID 删除该知识库的基本信息记录
        // 特殊：知识库需要最后删除，不然相关的配置会找不到
        knowledgeMapper.deleteById(id);
    }

    @Override
    public AiKnowledge getKnowledge(Long id) {
        //  调用 knowledgeMapper 的 selectById 方法，根据主键 ID 从数据库中查询并返回对应的 AI 知识库基本信息
        return knowledgeMapper.selectById(id);
    }

    @Override
    public AiKnowledge validateKnowledgeExists(Long id) {
        //  调用 knowledgeMapper 的 selectById 方法，根据主键 ID 从数据库中检索 AI 知识库记录
        AiKnowledge knowledge = knowledgeMapper.selectById(id);
        //  判断查询出来的知识库实体对象是否为空
        if (knowledge == null) {
            //  如果为空，说明知识库记录不存在，则抛出定义好的 KNOWLEDGE_NOT_EXISTS 业务异常
            throw exception(KNOWLEDGE_NOT_EXISTS);
        }
        //  如果校验通过，则返回查询到的 AI 知识库实体对象
        return knowledge;
    }

    @Override
    public PageResult<AiKnowledge> getKnowledgePage(AiKnowledgePageReqVO pageReqVO) {
        //  调用 knowledgeMapper 的 selectPage 方法，根据分页查询条件从数据库中分页查询 AI 知识库列表并返回结果
        return knowledgeMapper.selectPage(pageReqVO);
    }

    @Override
    public List<AiKnowledge> getKnowledgeSimpleListByStatus(Integer status) {
        //  调用 knowledgeMapper 的 selectListByStatus 方法，根据指定的状态条件从数据库中查询简易的 AI 知识库列表并返回
        return knowledgeMapper.selectListByStatus(status);
    }

}
