package com.szb.agent.admin.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.collection.ListUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import com.alibaba.cloud.ai.dashscope.rerank.DashScopeRerankOptions;
import com.alibaba.cloud.ai.model.RerankModel;
import com.alibaba.cloud.ai.model.RerankRequest;
import com.alibaba.cloud.ai.model.RerankResponse;
import com.szb.agent.admin.common.enums.AiDocumentSplitStrategyEnum;
import com.szb.agent.admin.common.enums.AiModelTypeEnum;
import com.szb.agent.admin.common.enums.CommonStatusEnum;
import com.szb.agent.admin.common.pojo.PageResult;
import com.szb.agent.admin.common.util.object.BeanUtils;
import com.szb.agent.admin.controller.admin.vo.knowledge.*;
import com.szb.agent.admin.domain.AiKnowledge;
import com.szb.agent.admin.domain.AiKnowledgeDocument;
import com.szb.agent.admin.domain.AiKnowledgeSegment;
import com.szb.agent.admin.domain.AiModel;
import com.szb.agent.admin.mapper.AiKnowledgeDocumentMapper;
import com.szb.agent.admin.mapper.AiKnowledgeMapper;
import com.szb.agent.admin.mapper.AiKnowledgeSegmentMapper;
import com.szb.agent.admin.service.AiKnowledgeSegmentService;
import com.szb.agent.admin.service.AiModelService;
import com.szb.agent.admin.splitter.MarkdownQaSplitter;
import com.szb.agent.admin.splitter.SemanticTextSplitter;
import com.szb.agent.admin.util.DocumentReaderUtils;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.document.Document;
import org.springframework.ai.tokenizer.TokenCountEstimator;
import org.springframework.ai.transformer.splitter.TextSplitter;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.stereotype.Service;

import java.util.*;

import static com.szb.agent.admin.common.constants.ErrorCodeConstants.*;
import static com.szb.agent.admin.common.exception.util.ServiceExceptionUtil.exception;
import static com.szb.agent.admin.common.util.collection.CollectionUtils.convertList;
import static org.springframework.ai.vectorstore.SearchRequest.SIMILARITY_THRESHOLD_ACCEPT_ALL;

/**
 * AI 知识库分片 Service 实现类
 */
@Service
@Slf4j
public class AiKnowledgeSegmentServiceImpl implements AiKnowledgeSegmentService {

    private static final String VECTOR_STORE_METADATA_KNOWLEDGE_ID = "knowledgeId";
    private static final String VECTOR_STORE_METADATA_DOCUMENT_ID = "documentId";
    private static final String VECTOR_STORE_METADATA_SEGMENT_ID = "segmentId";

    private static final Map<String, Class<?>> VECTOR_STORE_METADATA_TYPES = Map.of(
            VECTOR_STORE_METADATA_KNOWLEDGE_ID, String.class,
            VECTOR_STORE_METADATA_DOCUMENT_ID, String.class,
            VECTOR_STORE_METADATA_SEGMENT_ID, String.class);

    /**
     * Rerank 在向量检索时，检索数量 * 该系数，目的是为了提升 Rerank 的效果
     */
    private static final Integer RERANK_RETRIEVAL_FACTOR = 4;

    @Resource
    private AiKnowledgeSegmentMapper segmentMapper;

    @Resource
    private AiKnowledgeMapper knowledgeMapper;

    @Resource
    private AiKnowledgeDocumentMapper knowledgeDocumentMapper;

    @Resource
    private AiModelService modelService;

    @Resource
    private TokenCountEstimator tokenCountEstimator;

    @Override
    public PageResult<AiKnowledgeSegment> getKnowledgeSegmentPage(AiKnowledgeSegmentPageReqVO pageReqVO) {
        //  调用 segmentMapper 的 selectPage 方法，根据传入的分页请求参数 pageReqVO 进行分页查询并返回结果
        return segmentMapper.selectPage(pageReqVO);
    }

    @Override
    public void createKnowledgeSegmentBySplitContent(Long documentId, String content) {
        // 1. 校验
        //  校验并获取指定ID的知识库文档对象，若不存在则抛出异常
        AiKnowledgeDocument documentDO = validateKnowledgeDocumentExists(documentId);
        //  校验并获取该文档对应的知识库对象，若不存在则抛出异常
        AiKnowledge knowledgeDO = validateKnowledgeExists(documentDO.getKnowledgeId());
        //  根据知识库对象获取对应的向量数据库存储实例
        VectorStore vectorStore = getVectorStoreById(knowledgeDO);

        // 2. 文档切片（使用前端指定的切分策略）
        //  从文档对象中获取切分策略编码，并将其转换为对应的切分策略枚举值
        AiDocumentSplitStrategyEnum strategy = AiDocumentSplitStrategyEnum.fromCode(documentDO.getSplitStrategy());
        //  根据内容、最大 Token 数、切分策略以及文档 URL 运行切分算法，得到文档切片列表
        List<Document> documentSegments = splitContentByStrategy(content, documentDO.getSegmentMaxTokens(),
                strategy, documentDO.getUrl());

        // 3.1 存储切片
        //  将分段后的 Document 列表转换成 AiKnowledgeSegment 实体列表
        List<AiKnowledgeSegment> segmentDOs = convertList(documentSegments, segment -> {
            //  如果切片的文本内容为空，则直接返回 null，不进行后续转换
            if (StrUtil.isEmpty(segment.getText())) {
                //  返回空对象，过滤掉无内容的切片
                return null;
            }
            //  实例化并设置 AiKnowledgeSegment 的属性，包括知识库ID、文档ID、文本内容、内容长度、初始向量ID（置空）、Token估算数以及启用状态
            return new AiKnowledgeSegment().setKnowledgeId(documentDO.getKnowledgeId()).setDocumentId(documentId)
                    .setContent(segment.getText()).setContentLength(segment.getText().length())
                    .setVectorId(AiKnowledgeSegment.VECTOR_ID_EMPTY)
                    .setTokens(tokenCountEstimator.estimate(segment.getText()))
                    .setStatus(CommonStatusEnum.ENABLE.getStatus());
        });
        //  批量将转换后的段落切片记录插入到数据库中
        segmentMapper.insertBatch(segmentDOs);
        // 3.2 切片向量化
        //  循环遍历所有的文档切片，依次将切片写入向量数据库中
        for (int i = 0; i < documentSegments.size(); i++) {
            //  获取当前的 Document 对象
            Document segment = documentSegments.get(i);
            //  获取对应的数据库段落实体对象
            AiKnowledgeSegment segmentDO = segmentDOs.get(i);
            //  将该段落写入向量存储，并更新其对应的向量 ID 记录到数据库
            writeVectorStore(vectorStore, segmentDO, segment);
        }
    }

    @Override
    public void updateKnowledgeSegment(AiKnowledgeSegmentSaveReqVO reqVO) {
        // 1. 校验
        //  校验段落是否存在，获取修改前的旧段落数据
        AiKnowledgeSegment oldSegment = validateKnowledgeSegmentExists(reqVO.getId());

        // 2. 删除向量
        //  根据旧段落中记录的知识库ID获取对应的向量库存储实例
        VectorStore vectorStore = getVectorStoreById(oldSegment.getKnowledgeId());
        //  从向量数据库中删除该段落旧的向量记录
        deleteVectorStore(vectorStore, oldSegment);

        // 3.1 更新切片
        //  将前端保存请求对象转换为 AiKnowledgeSegment 数据库实体对象
        AiKnowledgeSegment newSegment = BeanUtils.toBean(reqVO, AiKnowledgeSegment.class);
        //  更新数据库中的段落记录
        segmentMapper.updateById(newSegment);
        // 3.2 重新向量化，必须开启状态
        //  判断旧的段落状态是否为启用状态，只有启用状态才需要重新进行向量化
        if (CommonStatusEnum.isEnable(oldSegment.getStatus())) {
            //  为新的段落对象重新设置知识库ID和文档ID，保证向量化时元数据完整
            newSegment.setKnowledgeId(oldSegment.getKnowledgeId()).setDocumentId(oldSegment.getDocumentId());
            //  将更新后的段落重新写入向量库中
            writeVectorStore(vectorStore, newSegment, new Document(newSegment.getContent()));
        }
    }

    @Override
    public void deleteKnowledgeSegment(Long id) {
        // 1. 校验段落存在
        //  校验并获取需要删除的段落数据，若不存在则抛出异常
        AiKnowledgeSegment segment = validateKnowledgeSegmentExists(id);

        // 2. 删除向量
        //  根据段落对应的知识库ID获取对应的向量库存储实例
        VectorStore vectorStore = getVectorStoreById(segment.getKnowledgeId());
        //  从向量库中删除该段落的向量记录
        deleteVectorStore(vectorStore, segment);

        // 3. 删除段落记录
        //  根据段落ID删除数据库中的段落记录
        segmentMapper.deleteById(id);
    }

    @Override
    public void deleteKnowledgeSegmentByDocumentId(Long documentId) {
        // 1. 查询需要删除的段落
        //  根据文档ID查询该文档下所有的知识库段落列表
        List<AiKnowledgeSegment> segments = segmentMapper.selectListByDocumentId(documentId);
        //  判断如果段落列表为空，则直接返回，无需后续删除操作
        if (CollUtil.isEmpty(segments)) {
            //  直接结束方法的执行
            return;
        }

        // 2. 批量删除段落记录
        //  提取段落列表中的所有段落ID，并在数据库中批量删除对应的记录
        segmentMapper.deleteByIds(convertList(segments, AiKnowledgeSegment::getId));

        // 3. 删除向量存储中的段落
        //  使用第一个段落的知识库ID获取对应的向量库存储实例
        VectorStore vectorStore = getVectorStoreById(segments.get(0).getKnowledgeId());
        //  提取段落列表中的所有向量ID，并从向量数据库中批量删除对应的向量数据
        vectorStore.delete(convertList(segments, AiKnowledgeSegment::getVectorId));
    }

    @Override
    public void updateKnowledgeSegmentStatus(AiKnowledgeSegmentUpdateStatusReqVO reqVO) {
        // 1. 校验
        //  校验段落是否存在，并获取该段落对象
        AiKnowledgeSegment segment = validateKnowledgeSegmentExists(reqVO.getId());

        // 2. 获取知识库向量实例
        //  根据段落对应的知识库ID获取对应的向量库存储实例
        VectorStore vectorStore = getVectorStoreById(segment.getKnowledgeId());

        // 3. 更新状态
        //  在数据库中更新段落的状态
        segmentMapper.updateById(new AiKnowledgeSegment().setId(reqVO.getId()).setStatus(reqVO.getStatus()));

        // 4. 更新向量
        //  如果更新后的状态是启用状态，则重新进行向量化并写入向量库
        if (CommonStatusEnum.isEnable(reqVO.getStatus())) {
            //  将段落内容构造成 Document 并写入向量数据库
            writeVectorStore(vectorStore, segment, new Document(segment.getContent()));
        } else {
            //  如果更新后的状态是停用状态，则从向量库中删除该段落的向量
            deleteVectorStore(vectorStore, segment);
        }
    }

    @Override
    public void reindexKnowledgeSegmentByKnowledgeId(Long knowledgeId) {
        // 1.1 校验知识库存在
        //  校验知识库是否存在，并获取知识库对象
        AiKnowledge knowledge = validateKnowledgeExists(knowledgeId);
        // 1.2 获取知识库向量实例
        //  根据知识库对象获取对应的向量数据库存储实例
        VectorStore vectorStore = getVectorStoreById(knowledge);

        // 2.1 查询知识库下的所有启用状态的段落
        //  查询指定知识库ID下所有启用状态的段落列表
        List<AiKnowledgeSegment> segments = segmentMapper.selectListByKnowledgeIdAndStatus(
                knowledgeId, CommonStatusEnum.ENABLE.getStatus());
        //  如果没有查到任何启用的段落，则直接返回
        if (CollUtil.isEmpty(segments)) {
            //  直接结束方法执行
            return;
        }
        // 2.2 遍历所有段落，重新索引
        //  遍历获取到的每一个段落记录
        for (AiKnowledgeSegment segment : segments) {
            // 删除旧的向量
            //  从向量数据库中删除该段落旧的向量记录
            deleteVectorStore(vectorStore, segment);
            // 重新创建向量
            //  将段落内容重新向量化并写入向量库中
            writeVectorStore(vectorStore, segment, new Document(segment.getContent()));
        }
        //  打印日志记录重新索引完成的信息，包括知识库ID及处理的段落数量
        log.info("[reindexKnowledgeSegmentByKnowledgeId][知识库({}) 重新索引完成，共处理 {} 个段落]",
                knowledgeId, segments.size());
    }

    private void writeVectorStore(VectorStore vectorStore, AiKnowledgeSegment segmentDO, Document segment) {
        // 1. 向量存储
        // 为什么要 toString 呢？因为部分 VectorStore 实现，不支持 Long 类型，例如说 QdrantVectorStore
        //  将知识库ID转换为字符串并存入文档的元数据 map 中
        segment.getMetadata().put(VECTOR_STORE_METADATA_KNOWLEDGE_ID, segmentDO.getKnowledgeId().toString());
        //  将文档ID转换为字符串并存入文档的元数据 map 中
        segment.getMetadata().put(VECTOR_STORE_METADATA_DOCUMENT_ID, segmentDO.getDocumentId().toString());
        //  将段落ID转换为字符串并存入文档的元数据 map 中
        segment.getMetadata().put(VECTOR_STORE_METADATA_SEGMENT_ID, segmentDO.getId().toString());
        //  将当前的 Document 切片对象包装成列表，并添加到向量数据库存储中
        vectorStore.add(List.of(segment));

        // 2. 更新向量 ID
        //  在数据库中更新段落记录，保存其对应的向量数据库中的向量ID
        segmentMapper.updateById(new AiKnowledgeSegment().setId(segmentDO.getId()).setVectorId(segment.getId()));
    }

    private void deleteVectorStore(VectorStore vectorStore, AiKnowledgeSegment segmentDO) {
        // 1. 更新向量 ID
        //  判断该段落的向量ID是否为空，若为空说明未写入向量库，直接返回
        if (StrUtil.isEmpty(segmentDO.getVectorId())) {
            //  直接结束方法执行
            return;
        }
        //  将该段落在数据库中的向量ID字段更新为空，逻辑上解除关联
        segmentMapper.updateById(new AiKnowledgeSegment().setId(segmentDO.getId())
                .setVectorId(AiKnowledgeSegment.VECTOR_ID_EMPTY));

        // 2. 删除向量
        //  从向量数据库中删除对应的向量数据
        vectorStore.delete(List.of(segmentDO.getVectorId()));
    }

    @Override
    public List<AiKnowledgeSegmentSearchRespVO> searchKnowledgeSegment(AiKnowledgeSegmentSearchReqVO reqVO) {
        // 1. 校验
        //  校验知识库是否存在，并获取知识库对象
        AiKnowledge knowledge = validateKnowledgeExists(reqVO.getKnowledgeId());

        // 2. 检索
        //  根据检索条件在知识库的向量存储中搜索相关的文档列表
        List<Document> documents = searchDocument(knowledge, reqVO);
        //  如果搜索结果为空，则返回空列表
        if (CollUtil.isEmpty(documents)) {
            //  返回空列表对象
            return ListUtil.empty();
        }

        // 3.1 段落召回
        //  从召回文档列表中提取所有向量ID，并根据这些ID批量查询数据库中的段落数据
        List<AiKnowledgeSegment> segments = segmentMapper
                .selectListByVectorIds(convertList(documents, Document::getId));
        //  如果查出的段落列表为空，则返回空列表
        if (CollUtil.isEmpty(segments)) {
            //  返回空列表对象
            return ListUtil.empty();
        }
        // 3.2 增加召回次数
        //  批量将召回出的段落在数据库中的检索召回次数加一
        segmentMapper.updateRetrievalCountIncrByIds(convertList(segments, AiKnowledgeSegment::getId));

        // 4. 构建结果
        //  将段落列表转换为对应的搜索响应结果 VO 列表
        List<AiKnowledgeSegmentSearchRespVO> result = convertList(segments, segment -> {
            //  在召回的文档列表中查找与当前段落的向量ID一致的 Document 对象
            Document document = CollUtil.findOne(documents, // 找到对应的文档
                    doc -> Objects.equals(doc.getId(), segment.getVectorId()));
            //  如果没有找到对应的文档，则直接返回 null
            if (document == null) {
                //  返回 null，过滤无关联对象
                return null;
            }
            //  将段落实体属性转换成 VO 属性，并设置该段落在向量检索中的相似度得分 Score
            return BeanUtils.toBean(segment, AiKnowledgeSegmentSearchRespVO.class)
                    .setScore(document.getScore());
        });
        //  按照相似度得分 Score 从高到低（降序）对检索结果列表进行排序
        result.sort((o1, o2) -> Double.compare(o2.getScore(), o1.getScore())); // 按照分数降序排序
        //  返回排序好的检索结果列表
        return result;
    }

    /**
     * 基于 Embedding + Rerank Model，检索知识库中的文档
     *
     * @param knowledge 知识库
     * @param reqVO     检索请求
     * @return 文档列表
     */
    private List<Document> searchDocument(AiKnowledge knowledge, AiKnowledgeSegmentSearchReqVO reqVO) {
        //  根据知识库对象获取对应的向量数据库存储实例
        VectorStore vectorStore = getVectorStoreById(knowledge);
        //  获取检索的数量，优先使用请求参数中的 TopK，若为空则使用知识库默认的 TopK
        Integer topK = ObjUtil.defaultIfNull(reqVO.getTopK(), knowledge.getTopK());
        //  获取相似度阈值，优先使用请求参数中的阈值，若为空则使用知识库默认的阈值
        Double similarityThreshold = ObjUtil.defaultIfNull(reqVO.getSimilarityThreshold(), knowledge.getSimilarityThreshold());

        // 1. 获取重排模型 (已升级为后台动态配置装配)
        //  获取当前系统中启用的重排模型 (RerankModel) 实例
        RerankModel activeRerankModel = getActiveRerankModel();

        // 2. 高级 RAG 优化步骤一：意图重写与关键词提炼
        // 如果输入是复杂的口语化长句，通过大模型重写为核心意图词，可以极大提升向量召回精度
        //  调用 rewriteQuery 方法，将用户口语化的长查询重写为更利于向量搜索的关键词
        String optimizedQuery = rewriteQuery(reqVO.getContent());

        // 3. 向量检索召回
        // 如果启用了重排模型，向量库召回数量扩大为 topK * 4 倍，保证精排阶段有足够候选切片
        //  如果启用了重排模型，则将向量数据库的检索数量 topK 乘以系数扩大，否则使用原始 topK
        int searchTopK = activeRerankModel != null ? topK * RERANK_RETRIEVAL_FACTOR : topK;
        //  如果启用了重排模型，则在第一阶段检索时不做分数过滤（接收所有），重排后再进行过滤；否则使用原阈值
        double searchSimilarityThreshold = activeRerankModel != null ? SIMILARITY_THRESHOLD_ACCEPT_ALL : similarityThreshold;
        //  构建向量相似度检索请求，指定检索的查询语句、检索数量、相似度阈值以及基于知识库ID的元数据过滤条件
        SearchRequest.Builder searchRequestBuilder = SearchRequest.builder()
                .query(optimizedQuery) // 🔍 使用改写后的检索 Query 进行相似度向量搜索
                .topK(searchTopK)
                .similarityThreshold(searchSimilarityThreshold)
                .filterExpression(new FilterExpressionBuilder()
                        .eq(VECTOR_STORE_METADATA_KNOWLEDGE_ID, reqVO.getKnowledgeId().toString()).build());
        //  执行向量相似度检索，获取初步召回的 Document 列表
        List<Document> documents = vectorStore.similaritySearch(searchRequestBuilder.build());
        //  判断如果检索出的文档列表为空，则直接返回空列表
        if (CollUtil.isEmpty(documents)) {
            //  返回检索为空的文档列表
            return documents;
        }

        // 4. 高级 RAG 优化步骤二：多路或重叠检索结果去重
        // 基于切片数据库的主键 ID 进行去重，防止重复语境干扰或浪费模型上下文空间
        //  创建一个 Set 集合用于记录已处理过的段落 ID，防止重复
        Set<String> seenSegmentIds = new HashSet<>();
        //  创建一个新的列表用来保存去重后的 Document 列表
        List<Document> uniqueDocuments = new ArrayList<>();
        //  遍历向量库召回的每一个 Document 文档切片
        for (Document doc : documents) {
            //  从文档元数据中获取段落 ID 属性
            Object segmentId = doc.getMetadata().get(VECTOR_STORE_METADATA_SEGMENT_ID);
            //  如果段落 ID 不为空，则进行去重判断
            if (segmentId != null) {
                //  将段落 ID 转换为字符串
                String segIdStr = segmentId.toString();
                //  如果该段落 ID 已经在 Set 中，说明是重复数据，直接跳过
                if (seenSegmentIds.contains(segIdStr)) {
                    //  跳过当前重复的文档切片
                    continue;
                }
                //  将当前段落 ID 添加到已处理集合中
                seenSegmentIds.add(segIdStr);
            }
            //  将唯一的文档切片加入到去重结果列表中
            uniqueDocuments.add(doc);
        }
        //  将原 documents 引用指向去重后的 uniqueDocuments 列表
        documents = uniqueDocuments;

        // 5. Rerank 重排序
        // 传入原始的详细提问（Cross-Encoder 重排模型更善于做原始复杂问题与文章段落的相关性精排）
        //  如果启用了重排模型，则调用重排模型对所有去重后的文档切片进行重排序
        if (activeRerankModel != null) {
            //  发起重排请求，传入原始提问、待重排的文档列表以及 TopN 限制参数
            RerankResponse rerankResponse = activeRerankModel.call(new RerankRequest(reqVO.getContent(), documents,
                    DashScopeRerankOptions.builder().withTopN(topK).build()));
            //  过滤出重排后相似度分数大于等于阈值的文档，并将重排结果转为 Document 列表
            documents = convertList(rerankResponse.getResults(),
                    documentWithScore -> documentWithScore.getScore() >= similarityThreshold
                            ? documentWithScore.getOutput() : null);
        }

        // 6. 高级 RAG 优化步骤三：动态 Token 预算截断 (Token Budgeting)
        // 累加返回的切片 Token 大小，超过预算上限则提前截断，保护上下文窗口并节约消耗成本
        //  创建一个新的列表用来保存满足 Token 预算限制的文档列表
        List<Document> budgetedDocuments = new ArrayList<>();
        //  初始化当前已累加的 Token 总数为 0
        int currentTokenSum = 0;
        //  设定防爆舱的最大 Token 上下文预算上限值为 8000
        int maxTokenBudget = 8000; // 默认防爆舱的最大上下文限制，可防止发送超长 Prompt
        //  遍历重排和过滤后的文档列表
        for (Document doc : documents) {
            //  估算当前文档切片的 Token 数量
            int docTokens = tokenCountEstimator.estimate(doc.getText());
            //  如果当前累计的 Token 数量加上当前文档切片 Token 超出预算，则打印警告并截断后续低得分切片
            if (currentTokenSum + docTokens > maxTokenBudget) {
                //  打印警告日志，记录已达预算上限，触发动态裁剪
                log.warn("知识检索召回的 Token 总数已达预算上限 [{}], 触发动态裁剪，其余低得分切片已被截断。", maxTokenBudget);
                //  跳出循环，不再添加后续的文档切片
                break;
            }
            //  将符合预算的文档切片添加到列表中
            budgetedDocuments.add(doc);
            //  累加已使用的 Token 总数
            currentTokenSum += docTokens;
        }
        //  将最终引用的 documents 指向满足 Token 预算裁剪后的列表
        documents = budgetedDocuments;

        //  返回最终的文档切片列表
        return documents;
    }

    /**
     * 利用后台激活 of ChatModel 对用户口语化查询进行核心意图改写与提取，以提高向量检索的召回率
     */
    private String rewriteQuery(String rawQuery) {
        //  判断原始查询语句是否为空，或者去除首尾空格后的长度是否小于6，若满足条件则无需改写，直接返回原始查询
        if (StrUtil.isEmpty(rawQuery) || rawQuery.trim().length() < 6) {
            //  直接返回原始查询内容
            return rawQuery;
        }
        try {
            // 查找数据库中当前激活的主对话模型
            //  查询数据库中所有启用的主对话大模型列表
            List<AiModel> chatModels = modelService.getModelListByStatusAndType(
                    CommonStatusEnum.ENABLE.getStatus(),
                    AiModelTypeEnum.CHAT.getType(),
                    null
            );
            //  如果查询到有启用的对话大模型，则取出第一个用于重写查询
            if (CollUtil.isNotEmpty(chatModels)) {
                //  根据第一个对话模型 ID 获取对应的 ChatModel 客户端实例
                ChatModel chatModel = modelService.getChatModel(chatModels.get(0).getId());
                // 构造简练的意图提取 Prompt 指令
                //  构造大模型改写意图的系统 Prompt 提示词指令
                String systemPrompt = "你是一个检索提问改写专家。请将用户在聊天中提问的口语化长句提炼、重写为 2~3 个最核心的搜索关键词或短句，" +
                        "去除无实际意义的问候语、修饰词和主观代词。直接输出重写后的结果（核心词以空格分隔），请勿附带任何解释文字或标点符号。";
                //  拼接用户原始问题的内容
                String userPrompt = "用户原始问题：" + rawQuery;

                //  调用大模型进行会话交互，传入提示词并获取改写响应
                String response = chatModel.call(userPrompt + "\n" + systemPrompt);
                //  判断大模型返回的改写内容是否不为空
                if (StrUtil.isNotEmpty(response)) {
                    //  去除响应内容前后的空格
                    String optimized = response.trim();
                    //  记录提问改写成功的日志
                    log.info("RAG 检索提问改写成功: [{}] ➔ [{}]", rawQuery, optimized);
                    //  返回改写后的关键词查询内容
                    return optimized;
                }
            }
        } catch (Exception e) {
            //  捕获异常，记录异常警告日志，并准备回退使用原始查询
            log.warn("RAG 检索提问重写失败，将回退使用用户原始提问。原因: {}", e.getMessage());
        }
        //  返回原始查询内容（作为降级保障）
        return rawQuery;
    }

    private RerankModel getActiveRerankModel() {
        try {
            //  从数据库中获取所有状态为启用、且类型为 RERANK 的重排模型列表
            List<AiModel> rerankModels = modelService.getModelListByStatusAndType(
                    CommonStatusEnum.ENABLE.getStatus(),
                    AiModelTypeEnum.RERANK.getType(),
                    null
            );
            //  如果查询到的重排模型列表不为空，则获取对应的 RerankModel 实例
            if (CollUtil.isNotEmpty(rerankModels)) {
                //  根据第一个重排模型 ID 获取并返回重排模型对象
                return modelService.getRerankModel(rerankModels.get(0).getId());
            }
        } catch (Exception e) {
            //  捕获异常，记录加载重排模型失败的错误日志
            log.error("Failed to load RerankModel from database, falling back to static context bean", e);
        }
        //  发生异常或未获取到重排模型时，返回 null
        return null;
    }

    @Override
    public List<AiKnowledgeSegment> splitContent(String url, Integer segmentMaxTokens) {
        // 1. 读取 URL 内容
        //  调用工具类方法，根据提供的 URL 读取其文档正文内容
        String content = DocumentReaderUtils.readUrl(url);

        // 2.1 自动检测文档类型并选择策略
        //  根据文档内容和 URL 自动检测出最适合的文档切分策略
        AiDocumentSplitStrategyEnum strategy = detectDocumentStrategy(content, url);
        // 2.2 文档切片
        //  根据切片策略将文档内容切分成 Document 列表
        List<Document> documentSegments = splitContentByStrategy(content, segmentMaxTokens, strategy, url);

        // 3. 转换为段落对象
        //  将 Document 切片列表转换为 AiKnowledgeSegment 段落对象列表并返回
        return convertList(documentSegments, segment -> {
            //  如果切片的文本内容为空，则过滤掉
            if (StrUtil.isEmpty(segment.getText())) {
                //  返回空对象，进行过滤
                return null;
            }
            //  实例化并设置 AiKnowledgeSegment 的属性，包括内容、内容长度和估算的 Token 数
            return new AiKnowledgeSegment()
                    .setContent(segment.getText())
                    .setContentLength(segment.getText().length())
                    .setTokens(tokenCountEstimator.estimate(segment.getText()));
        });
    }

    /**
     * 校验段落是否存在
     *
     * @param id 文档编号
     * @return 段落信息
     */
    private AiKnowledgeSegment validateKnowledgeSegmentExists(Long id) {
        //  根据主键 ID 在数据库中查询知识库段落对象
        AiKnowledgeSegment knowledgeSegment = segmentMapper.selectById(id);
        //  如果查询结果为空，说明该段落不存在
        if (knowledgeSegment == null) {
            //  抛出段落不存在的业务异常
            throw exception(KNOWLEDGE_SEGMENT_NOT_EXISTS);
        }
        //  返回查询到的有效段落对象
        return knowledgeSegment;
    }

    private VectorStore getVectorStoreById(AiKnowledge knowledge) {
        //  根据知识库对应的嵌入模型 ID 和元数据类型，从模型服务中获取或创建向量数据库存储实例
        return modelService.getOrCreateVectorStore(knowledge.getEmbeddingModelId(), VECTOR_STORE_METADATA_TYPES);
    }

    private VectorStore getVectorStoreById(Long knowledgeId) {
        //  校验知识库是否存在，并获取知识库对象
        AiKnowledge knowledge = validateKnowledgeExists(knowledgeId);
        //  根据知识库对象获取对应的向量数据库存储实例并返回
        return getVectorStoreById(knowledge);
    }

    /**
     * 根据策略切分内容
     *
     * @param content          文档内容
     * @param segmentMaxTokens 分段的最大 Token 数
     * @param strategy         切片策略
     * @param url              文档 URL（用于自动检测文件类型）
     * @return 切片后的文档列表
     */
    @SuppressWarnings("EnhancedSwitchMigration")
    private List<Document> splitContentByStrategy(String content, Integer segmentMaxTokens,
                                                  AiDocumentSplitStrategyEnum strategy, String url) {
        // 自动检测策略
        //  如果当前策略为自动策略，则根据内容和 URL 动态自动检测适合的切片策略
        if (strategy == AiDocumentSplitStrategyEnum.AUTO) {
            //  检测文档类型并更新策略变量
            strategy = detectDocumentStrategy(content, url);
            //  打印自动检测到的文档切分策略日志
            log.info("[splitContentByStrategy][自动检测到文档策略: {}]", strategy.getName());
        }
        // 根据策略切分
        //  声明一个文本切分器
        TextSplitter textSplitter;
        //  根据不同的切片策略，实例化对应的 TextSplitter 实现类
        switch (strategy) {
            case MARKDOWN_QA:
                //  如果是 Markdown QA 策略，构建 MarkdownQaSplitter 实例
                textSplitter = new MarkdownQaSplitter(segmentMaxTokens);
                //  结束分支
                break;
            case SEMANTIC:
                //  如果是语义切片策略，构建 SemanticTextSplitter 实例
                textSplitter = new SemanticTextSplitter(segmentMaxTokens);
                //  结束分支
                break;
            case PARAGRAPH:
                //  如果是段落切片策略，构建无重叠的 SemanticTextSplitter 实例
                textSplitter = new SemanticTextSplitter(segmentMaxTokens, 0); // 段落切分，无重叠
                //  结束分支
                break;
            case TOKEN:
            default:
                //  默认或 Token 策略，构建 TokenTextSplitter 实例
                textSplitter = buildTokenTextSplitter(segmentMaxTokens);
                //  结束分支
                break;
        }
        // 执行切分
        //  将文本包装为 Document 对象，调用切片器的 apply 方法进行文本切片，并返回切片列表
        return textSplitter.apply(Collections.singletonList(new Document(content)));
    }

    /**
     * 自动检测文档类型并选择切片策略
     *
     * @param content 文档内容
     * @param url     文档 URL
     * @return 推荐的切片策略
     */
    private AiDocumentSplitStrategyEnum detectDocumentStrategy(String content, String url) {
        //  判断如果内容为空，则默认返回 Token 切分策略
        if (StrUtil.isEmpty(content)) {
            //  返回 Token 切片策略
            return AiDocumentSplitStrategyEnum.TOKEN;
        }
        // 1. 检测 Markdown QA 格式
        //  检查内容是否符合 Markdown QA 的特定格式
        if (isMarkdownQaFormat(content, url)) {
            //  如果符合，则返回 Markdown QA 切分策略
            return AiDocumentSplitStrategyEnum.MARKDOWN_QA;
        }
        // 2. 检测普通 Markdown 文档
        //  检查 URL 是否为普通的 Markdown 文件的扩展名
        if (isMarkdownDocument(url)) {
            //  如果是 Markdown 文档，则返回语义切片策略
            return AiDocumentSplitStrategyEnum.SEMANTIC;
        }
        // 3. 默认使用语义切分（比 Token 切分更智能）
        //  默认回退使用语义切分策略
        return AiDocumentSplitStrategyEnum.SEMANTIC;
    }

    /**
     * 检测是否为 Markdown QA 格式
     * 特征：包含多个二级标题（## ）且标题后紧跟答案内容
     */
    private boolean isMarkdownQaFormat(String content, String url) {
        // 文件扩展名判断
        //  如果 URL 不为空，且扩展名不是 .md，则直接返回 false，非 md 格式不算 QA
        if (StrUtil.isNotEmpty(url) && !url.toLowerCase().endsWith(".md")) {
            //  返回 false
            return false;
        }

        // 统计二级标题数量
        //  按行过滤以 "## " 开头的行，并统计个数
        long h2Count = content.lines()
                .filter(line -> line.trim().startsWith("## "))
                .count();

        // 要求一：至少包含 2 个二级标题才认为是 QA 格式
        //  如果二级标题数量少于 2，不符合 QA 格式的特征，返回 false
        if (h2Count < 2) {
            //  返回 false
            return false;
        }

        // 要求二：检查标题占比（QA 文档标题行数相对较多），如果二级标题占比超过 10%，认为是 QA 格式
        //  统计内容的总行数
        long totalLines = content.lines().count();
        //  计算二级标题的比例
        double h2Ratio = (double) h2Count / totalLines;
        //  如果比例大于 10%，则确认为 QA 格式，否则不认为
        return h2Ratio > 0.1;
    }

    /**
     * 检测是否为 Markdown 文档
     */
    private boolean isMarkdownDocument(String url) {
        //  判断 URL 是否以 ".md" 或 ".markdown" 结尾（不区分大小写）
        return StrUtil.endWithAnyIgnoreCase(url, ".md", ".markdown");
    }

    /**
     * 构建基于 Token 的文本切片器（原有逻辑保留）
     */
    private static TextSplitter buildTokenTextSplitter(Integer segmentMaxTokens) {
        //  使用 TokenTextSplitter 的 Builder 构建器配置并返回一个文本切片器实例
        return TokenTextSplitter.builder()
                .withChunkSize(segmentMaxTokens)
                .withMinChunkSizeChars(Integer.MAX_VALUE) // 忽略字符的截断
                .withMinChunkLengthToEmbed(1) // 允许的最小有效分段长度
                .withMaxNumChunks(Integer.MAX_VALUE)
                .withKeepSeparator(true) // 保留分隔符
                .build();
    }

    @Override
    public List<AiKnowledgeSegmentProcessRespVO> getKnowledgeSegmentProcessList(List<Long> documentIds) {
        //  判断如果传入的文档ID列表为空，则直接返回空列表
        if (CollUtil.isEmpty(documentIds)) {
            //  返回空列表
            return Collections.emptyList();
        }
        //  根据文档ID列表从数据库查询分片处理进度的 VO 列表并返回
        return segmentMapper.selectProcessList(documentIds);
    }

    @Override
    public Long createKnowledgeSegment(AiKnowledgeSegmentSaveReqVO createReqVO) {
        // 1.1 校验文档是否存在
        //  校验并获取指定文档 ID 对应的文档对象，若不存在则抛出异常
        AiKnowledgeDocument document = validateKnowledgeDocumentExists(createReqVO.getDocumentId());
        // 1.2 获取知识库信息
        //  校验并获取该文档对应的知识库对象，若不存在则抛出异常
        AiKnowledge knowledge = validateKnowledgeExists(document.getKnowledgeId());
        // 1.3 校验 token 熟练
        //  估算传入的段落内容的 Token 数量
        Integer tokens = tokenCountEstimator.estimate(createReqVO.getContent());
        //  判断估算的 Token 数是否超出了文档配置的最大分段 Token 限制
        if (tokens > document.getSegmentMaxTokens()) {
            //  超出限制则抛出段落内容过长的业务异常
            throw exception(KNOWLEDGE_SEGMENT_CONTENT_TOO_LONG, tokens, document.getSegmentMaxTokens());
        }

        // 2. 保存段落
        //  将前端保存请求对象转换为段落实体对象，并设置知识库ID、文档ID、内容长度、Token数、默认置空的向量ID、检索次数（设为0）以及启用状态
        AiKnowledgeSegment segment = BeanUtils.toBean(createReqVO, AiKnowledgeSegment.class)
                .setKnowledgeId(knowledge.getId()).setDocumentId(document.getId())
                .setContentLength(createReqVO.getContent().length()).setTokens(tokens)
                .setVectorId(AiKnowledgeSegment.VECTOR_ID_EMPTY)
                .setRetrievalCount(0).setStatus(CommonStatusEnum.ENABLE.getStatus());
        //  将段落实体插入到数据库中
        segmentMapper.insert(segment);

        // 3. 向量化
        //  将保存后的段落向量化并写入知识库对应的向量数据库中
        writeVectorStore(getVectorStoreById(knowledge), segment, new Document(segment.getContent()));
        //  返回新增的段落 ID
        return segment.getId();
    }

    @Override
    public AiKnowledgeSegment getKnowledgeSegment(Long id) {
        //  根据主键 ID 在数据库中查询并返回对应的知识库段落对象
        return segmentMapper.selectById(id);
    }

    @Override
    public List<AiKnowledgeSegment> getKnowledgeSegmentList(Collection<Long> ids) {
        //  判断传入的主键 ID 集合是否为空，若为空则直接返回空列表
        if (CollUtil.isEmpty(ids)) {
            //  返回空列表
            return Collections.emptyList();
        }
        //  根据 ID 集合在数据库中批量查询并返回对应的段落列表
        return segmentMapper.selectByIds(ids);
    }

    private AiKnowledge validateKnowledgeExists(Long id) {
        //  根据主键 ID 在数据库中查询知识库对象
        AiKnowledge knowledge = knowledgeMapper.selectById(id);
        //  如果查询结果为空，说明该知识库不存在
        if (knowledge == null) {
            //  抛出知识库不存在的业务异常
            throw exception(KNOWLEDGE_NOT_EXISTS);
        }
        //  返回查询到的有效知识库对象
        return knowledge;
    }

    private AiKnowledgeDocument validateKnowledgeDocumentExists(Long id) {
        //  根据主键 ID 在数据库中查询知识库文档对象
        AiKnowledgeDocument document = knowledgeDocumentMapper.selectById(id);
        //  如果查询结果为空，说明该文档不存在
        if (document == null) {
            //  抛出文档不存在的业务异常
            throw exception(KNOWLEDGE_DOCUMENT_NOT_EXISTS);
        }
        //  返回查询到的有效文档对象
        return document;
    }

}
