package com.szb.agent.admin.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.ObjUtil;
import com.szb.agent.admin.common.enums.CommonStatusEnum;
import com.szb.agent.admin.common.pojo.PageResult;
import com.szb.agent.admin.common.util.object.BeanUtils;
import com.szb.agent.admin.controller.admin.vo.knowledge.*;
import com.szb.agent.admin.domain.AiKnowledge;
import com.szb.agent.admin.domain.AiKnowledgeDocument;
import com.szb.agent.admin.mapper.AiKnowledgeDocumentMapper;
import com.szb.agent.admin.mapper.AiKnowledgeMapper;
import com.szb.agent.admin.service.AiKnowledgeDocumentService;
import com.szb.agent.admin.service.AiKnowledgeSegmentService;
import com.szb.agent.admin.util.DocumentReaderUtils;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tokenizer.TokenCountEstimator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

import static com.szb.agent.admin.common.constants.ErrorCodeConstants.KNOWLEDGE_DOCUMENT_NOT_EXISTS;
import static com.szb.agent.admin.common.constants.ErrorCodeConstants.KNOWLEDGE_NOT_EXISTS;
import static com.szb.agent.admin.common.exception.util.ServiceExceptionUtil.exception;
import static com.szb.agent.admin.common.util.collection.CollectionUtils.convertList;

/**
 * AI 知识库文档 Service 实现类
 */
@Slf4j
@Service
public class AiKnowledgeDocumentServiceImpl implements AiKnowledgeDocumentService {

    @Resource
    private AiKnowledgeDocumentMapper knowledgeDocumentMapper;

    @Resource
    private TokenCountEstimator tokenCountEstimator;

    @Resource
    private AiKnowledgeSegmentService knowledgeSegmentService;

    @Resource
    private AiKnowledgeMapper knowledgeMapper;

    @Override
    public Long createKnowledgeDocument(AiKnowledgeDocumentCreateReqVO createReqVO) {
        //  校验传入的知识库ID对应的知识库是否存在
        validateKnowledgeExists(createReqVO.getKnowledgeId());

        //  根据传入的URL读取文档内容，并进行垃圾文本清洗
        String content = cleanGarbageText(readUrl(createReqVO.getUrl()));

        //  将创建请求参数转换为 AI 知识库文档实体对象，并设置额外的属性
        AiKnowledgeDocument documentDO = BeanUtils.toBean(createReqVO, AiKnowledgeDocument.class)
                //  使用雪花算法自动生成并设置业务唯一编码，以满足非空约束
                .setCode(IdUtil.getSnowflakeNextIdStr()) // 自动生成业务唯一编码，防止数据库级别非空约束报错
                //  设置清洗后的文档内容，文档内容长度，估算的Token数量，以及设置为启用状态
                .setContent(content).setContentLength(content.length()).setTokens(tokenCountEstimator.estimate(content))
                .setStatus(CommonStatusEnum.ENABLE.getStatus());
        //  将文档实体对象插入数据库
        knowledgeDocumentMapper.insert(documentDO);

        //  异步发起对该文档的切片和索引处理
        knowledgeSegmentService.createKnowledgeSegmentBySplitContentAsync(documentDO.getId(), content);
        //  返回新增的文档主键ID
        return documentDO.getId();
    }

    @Override
    public List<Long> createKnowledgeDocumentList(AiKnowledgeDocumentCreateListReqVO createListReqVO) {
        //  校验传入的知识库ID对应的知识库是否存在
        validateKnowledgeExists(createListReqVO.getKnowledgeId());

        //  遍历请求中的文档列表，分别读取每个文档的 URL 内容并进行垃圾文本清洗，收集清洗后的内容列表
        List<String> contents = convertList(createListReqVO.getList(),
                document -> cleanGarbageText(readUrl(document.getUrl())));

        //  初始化一个大小与请求列表相等的文档实体列表，用于批量插入
        List<AiKnowledgeDocument> documentDOs = new ArrayList<>(createListReqVO.getList().size());
        //  循环遍历请求中的文档列表
        for (int i = 0; i < createListReqVO.getList().size(); i++) {
            //  获取当前索引对应的文档请求对象
            AiKnowledgeDocumentCreateListReqVO.Document documentVO = createListReqVO.getList().get(i);
            //  获取当前索引对应的已清洗文档内容
            String content = contents.get(i);
            //  将文档请求对象转换为实体对象，并设置知识库ID、编码、内容、长度、Token、切片参数和状态，然后加入列表中
            documentDOs.add(BeanUtils.toBean(documentVO, AiKnowledgeDocument.class)
                    //  设置关联的知识库 ID
                    .setKnowledgeId(createListReqVO.getKnowledgeId())
                    //  生成并设置雪花算法的业务唯一编码
                    .setCode(IdUtil.getSnowflakeNextIdStr()) // 自动生成业务唯一编码
                    //  设置处理后的文档内容，长度以及估算的 token 数量
                    .setContent(content).setContentLength(content.length())
                    .setTokens(tokenCountEstimator.estimate(content))
                    //  设置单个切片的最大 token 数 and 切片策略
                    .setSegmentMaxTokens(createListReqVO.getSegmentMaxTokens())
                    .setSplitStrategy(createListReqVO.getSplitStrategy())
                    //  设置文档的状态为启用
                    .setStatus(CommonStatusEnum.ENABLE.getStatus()));
        }
        //  批量向数据库中插入文档实体列表
        knowledgeDocumentMapper.insertBatch(documentDOs);

        //  遍历插入成功的文档实体列表，逐个异步发起切片创建任务
        documentDOs.forEach(documentDO -> knowledgeSegmentService
                .createKnowledgeSegmentBySplitContentAsync(documentDO.getId(), documentDO.getContent()));
        //  将文档实体列表转换为文档主键 ID 列表并返回
        return convertList(documentDOs, AiKnowledgeDocument::getId);
    }

    /**
     * 清洗文本中的无意义垃圾内容，如 javascript:void(0); 等，防止干扰向量化语义和模型召回效果
     */
    private String cleanGarbageText(String content) {
        //  判断传入的文本内容是否为空
        if (content == null) {
            //  若为空，则返回空字符串
            return "";
        }
        //  清洗并替换文本中的 javascript:void(0);, javascript:void(0) 以及 javascript:; 无意义的字符
        return content
                .replace("javascript:void(0);", "")
                .replace("javascript:void(0)", "")
                .replace("javascript:;", "");
    }

    @Override
    public PageResult<AiKnowledgeDocument> getKnowledgeDocumentPage(AiKnowledgeDocumentPageReqVO pageReqVO) {
        //  根据分页查询参数，从数据库中分页查询知识库文档列表并返回
        return knowledgeDocumentMapper.selectPage(pageReqVO);
    }

    @Override
    public AiKnowledgeDocument getKnowledgeDocument(Long id) {
        //  根据文档主键 ID，从数据库中查询并返回对应的知识库文档实体
        return knowledgeDocumentMapper.selectById(id);
    }

    @Override
    public void updateKnowledgeDocument(AiKnowledgeDocumentUpdateReqVO reqVO) {
        //  校验需要更新的文档是否存在，若不存在则抛出异常，存在则获取其旧的文档信息
        AiKnowledgeDocument oldDocument = validateKnowledgeDocumentExists(reqVO.getId());

        //  将更新请求对象转换为文档实体对象
        AiKnowledgeDocument document = BeanUtils.toBean(reqVO, AiKnowledgeDocument.class);
        //  根据主键 ID 更新数据库中的文档信息
        knowledgeDocumentMapper.updateById(document);

        //  判断切片最大 Tokens 是否发生变化
        boolean tokenChanged = reqVO.getSegmentMaxTokens() != null
                && ObjUtil.notEqual(reqVO.getSegmentMaxTokens(), oldDocument.getSegmentMaxTokens());
        //  判断切片策略是否发生变化
        boolean strategyChanged = reqVO.getSplitStrategy() != null
                && ObjUtil.notEqual(reqVO.getSplitStrategy(), oldDocument.getSplitStrategy());
        //  如果旧文档处于启用状态，并且最大 tokens 或切片策略发生了变化，则需要重新对段落进行切片索引
        if (CommonStatusEnum.isEnable(oldDocument.getStatus()) && (tokenChanged || strategyChanged)) {
            //  删除该文档关联的旧的段落切片
            knowledgeSegmentService.deleteKnowledgeSegmentByDocumentId(reqVO.getId());
            //  异步重新对该文档的内容进行切片并入库
            knowledgeSegmentService.createKnowledgeSegmentBySplitContentAsync(reqVO.getId(), oldDocument.getContent());
        }
    }

    @Override
    public void updateKnowledgeDocumentStatus(AiKnowledgeDocumentUpdateStatusReqVO reqVO) {
        //  校验需要更新状态 of 文档是否存在，若不存在抛出异常，并返回当前文档实体
        AiKnowledgeDocument document = validateKnowledgeDocumentExists(reqVO.getId());

        //  更新文档在数据库中的启用/禁用状态
        knowledgeDocumentMapper.updateById(new AiKnowledgeDocument()
                .setId(reqVO.getId()).setStatus(reqVO.getStatus()));

        //  判断更新后的状态是否为启用状态
        if (CommonStatusEnum.isEnable(reqVO.getStatus())) {
            //  若启用，则异步重新生成文档的段落切片
            knowledgeSegmentService.createKnowledgeSegmentBySplitContentAsync(reqVO.getId(), document.getContent());
        } else {
            //  若禁用，则删除该文档关联的所有段落切片
            knowledgeSegmentService.deleteKnowledgeSegmentByDocumentId(reqVO.getId());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteKnowledgeDocument(Long id) {
        //  校验待删除的文档是否存在
        validateKnowledgeDocumentExists(id);

        //  从数据库中物理或逻辑删除对应的文档记录
        knowledgeDocumentMapper.deleteById(id);

        //  级联删除该文档关联的所有段落切片
        knowledgeSegmentService.deleteKnowledgeSegmentByDocumentId(id);
    }

    @Override
    public AiKnowledgeDocument validateKnowledgeDocumentExists(Long id) {
        //  根据文档 ID 查询文档实体
        AiKnowledgeDocument knowledgeDocument = knowledgeDocumentMapper.selectById(id);
        //  判断查询出的文档实体是否为空
        if (knowledgeDocument == null) {
            //  若为空，则抛出文档不存在的业务异常
            throw exception(KNOWLEDGE_DOCUMENT_NOT_EXISTS);
        }
        //  返回查询到的文档对象
        return knowledgeDocument;
    }

    @Override
    public String readUrl(String url) {
        //  调用文档读取工具类，从指定的 URL 中读取并解析成文本内容返回
        return DocumentReaderUtils.readUrl(url);
    }

    private void validateKnowledgeExists(Long id) {
        //  根据知识库 ID 查询知识库实体
        AiKnowledge knowledge = knowledgeMapper.selectById(id);
        //  判断查询到的知识库实体是否为空
        if (knowledge == null) {
            //  若为空，说明关联的知识库不存在，抛出知识库不存在的业务异常
            throw exception(KNOWLEDGE_NOT_EXISTS);
        }
    }

    @Override
    public List<AiKnowledgeDocument> getKnowledgeDocumentList(Collection<Long> ids) {
        //  判断传入的文档 ID 集合是否为空
        if (CollUtil.isEmpty(ids)) {
            //  若为空，则直接返回空列表
            return Collections.emptyList();
        }
        //  批量从数据库中查询并返回指定的文档列表
        return knowledgeDocumentMapper.selectByIds(ids);
    }

    @Override
    public List<AiKnowledgeDocument> getKnowledgeDocumentListByKnowledgeId(Long knowledgeId) {
        //  根据知识库 ID，从数据库中查询属于该知识库的所有文档列表并返回
        return knowledgeDocumentMapper.selectListByKnowledgeId(knowledgeId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteKnowledgeDocumentByKnowledgeId(Long knowledgeId) {
        //  根据知识库 ID 查询该知识库下的所有文档列表
        List<AiKnowledgeDocument> documents = knowledgeDocumentMapper.selectListByKnowledgeId(knowledgeId);
        //  判断查询出的文档列表是否为空
        if (CollUtil.isEmpty(documents)) {
            //  若为空，直接返回，不做后续处理
            return;
        }

        //  循环遍历每一个文档对象
        for (AiKnowledgeDocument document : documents) {
            //  调用删除文档方法，删除该文档及其对应的切片
            deleteKnowledgeDocument(document.getId());
        }
    }

}
