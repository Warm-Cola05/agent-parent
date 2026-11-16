package com.szb.agent.admin.service.impl;

import cn.hutool.core.codec.Base64;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.io.file.FileNameUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpUtil;
import com.google.common.collect.Maps;
import com.szb.agent.admin.common.constants.ErrorCodeConstants;
import com.szb.agent.admin.common.enums.AiPlatformEnum;
import com.szb.agent.admin.common.enums.CommonStatusEnum;
import com.szb.agent.admin.common.pojo.CommonResult;
import com.szb.agent.admin.common.pojo.PageResult;
import com.szb.agent.admin.common.util.object.BeanUtils;
import com.szb.agent.admin.controller.admin.vo.*;
import com.szb.agent.admin.controller.admin.vo.knowledge.AiKnowledgeSegmentSearchReqVO;
import com.szb.agent.admin.controller.admin.vo.knowledge.AiKnowledgeSegmentSearchRespVO;
import com.szb.agent.admin.domain.*;
import com.fasterxml.jackson.core.type.TypeReference;
import com.szb.agent.admin.controller.admin.vo.graph.AiGraphExecutionTriggerReqVO;
import com.szb.agent.admin.domain.AiGraphCheckpoint;
import com.szb.agent.admin.domain.AiGraphExecution;
import com.szb.agent.admin.domain.AiGraphTemplate;
import com.szb.agent.admin.mapper.AiChatMessageMapper;
import com.szb.agent.admin.mapper.AiGraphTemplateMapper;
import com.szb.agent.admin.mcp.McpClientManager;
import com.szb.agent.admin.service.*;
import org.jetbrains.annotations.NotNull;
import org.springframework.ai.tool.definition.ToolDefinition;
import com.szb.agent.admin.util.AiUtils;
import com.szb.agent.admin.util.FileTypeUtils;
import com.szb.agent.admin.util.ReactiveStreamUtils;
import com.szb.agent.admin.websearch.AiWebSearchClient;
import com.szb.agent.admin.websearch.dto.AiWebSearchRequest;
import com.szb.agent.admin.websearch.dto.AiWebSearchResponse;
import io.modelcontextprotocol.client.McpSyncClient;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.StreamingChatModel;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.mcp.SyncMcpToolCallbackProvider;
import org.springframework.ai.mcp.client.common.autoconfigure.properties.McpClientCommonProperties;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.resolution.ToolCallbackResolver;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Flux;

import java.util.concurrent.TimeUnit;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

import static com.szb.agent.admin.common.constants.ErrorCodeConstants.CHAT_CONVERSATION_NOT_EXISTS;
import static com.szb.agent.admin.common.constants.ErrorCodeConstants.CHAT_MESSAGE_NOT_EXIST;
import static com.szb.agent.admin.common.exception.util.ServiceExceptionUtil.exception;
import static com.szb.agent.admin.common.pojo.CommonResult.error;
import static com.szb.agent.admin.common.pojo.CommonResult.success;
import static com.szb.agent.admin.common.util.collection.CollectionUtils.convertList;
import static com.szb.agent.admin.common.util.collection.CollectionUtils.convertSet;


/**
 * AI 聊天消息 Service 实现类
 */
@Service
@Slf4j
public class AiChatMessageServiceImpl implements AiChatMessageService {

    /**
     * 联网搜索的结束数
     */
    private static final Integer WEB_SEARCH_COUNT = 10;

    /**
     * 知识库转 {@link UserMessage} 的内容模版
     */
    private static final String KNOWLEDGE_USER_MESSAGE_TEMPLATE = "使用 <Reference></Reference> 标记中的内容作为本次对话的参考:\n\n" +
            "%s\n\n" + // 多个 <Reference></Reference> 的拼接
            "回答要求：\n- 避免提及你是从 <Reference></Reference> 获取的知识。";

    private static final String WEB_SEARCH_USER_MESSAGE_TEMPLATE = "使用 <WebSearch></WebSearch> 标记中的内容作为本次对话的参考:\n\n" +
            "%s\n\n" + // 多个 <WebSearch></WebSearch> 的拼接
            "回答要求：\n- 避免提及你是从 <WebSearch></WebSearch> 获取的知识。";

    /**
     * 附件转 ${@link UserMessage} 的内容模版
     */
    @SuppressWarnings("TextBlockMigration")
    private static final String Attachment_USER_MESSAGE_TEMPLATE = "使用 <Attachment></Attachment> 标记用户对话上传的附件内容:\n\n" +
            "%s\n\n" + // 多个 <Attachment></Attachment> 的拼接
            "回答要求：\n- 避免提及 <Attachment></Attachment> 附件的编码格式。";

    @Resource
    private AiChatMessageMapper chatMessageMapper;
    @Resource
    private AiChatConversationService chatConversationService;
    @Resource
    private AiChatRoleService chatRoleService;
    @Resource
    private AiModelService modalService;
    @Resource
    private AiKnowledgeSegmentService knowledgeSegmentService;
    @Resource
    private AiKnowledgeDocumentService knowledgeDocumentService;
    @Resource
    private AiToolService toolService;
    @Resource
    private AiVectorMemoryService vectorMemoryService;

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Resource
    private ObjectMapper objectMapper;

    private String writeValueAsString(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            log.error("[Redis] 序列化消息失败", e);
            return "";
        }
    }

    private <T> List<T> readListValue(String json, Class<T> clazz) {
        try {
            return objectMapper.readValue(json, objectMapper.getTypeFactory().constructCollectionType(List.class, clazz));
        } catch (Exception e) {
            log.error("[Redis] 反序列化消息列表失败", e);
            return new ArrayList<>();
        }
    }

    private List<AiChatMessage> getShortTermHistory(Long conversationId, int maxContexts) {
        String redisKey = "chat:history:" + conversationId;
        String json = stringRedisTemplate.opsForValue().get(redisKey);
        List<AiChatMessage> historyMessages;
        if (StrUtil.isNotBlank(json)) {
            historyMessages = readListValue(json, AiChatMessage.class);
            log.info("[Redis] 命中短期记忆缓存, key: {}, 消息数量: {}", redisKey, historyMessages.size());
        } else {
            log.info("[Redis] 短期记忆未命中，从 MySQL 加载历史对话, conversationId: {}", conversationId);
            historyMessages = chatMessageMapper.selectListByConversationId(conversationId);
            int limit = maxContexts * 2;
            if (historyMessages.size() > limit) {
                historyMessages = historyMessages.subList(historyMessages.size() - limit, historyMessages.size());
            }
            stringRedisTemplate.opsForValue().set(redisKey, writeValueAsString(historyMessages), 1, TimeUnit.HOURS);
        }
        return historyMessages;
    }

    private void appendToShortTermHistory(Long conversationId, AiChatMessage msg, int maxContexts) {
        String redisKey = "chat:history:" + conversationId;
        String json = stringRedisTemplate.opsForValue().get(redisKey);
        List<AiChatMessage> historyMessages;
        if (StrUtil.isNotBlank(json)) {
            historyMessages = readListValue(json, AiChatMessage.class);
        } else {
            historyMessages = chatMessageMapper.selectListByConversationId(conversationId);
        }
        historyMessages.add(msg);
        int limit = maxContexts * 2;
        if (historyMessages.size() > limit) {
            historyMessages = historyMessages.subList(historyMessages.size() - limit, historyMessages.size());
        }
        stringRedisTemplate.opsForValue().set(redisKey, writeValueAsString(historyMessages), 1, TimeUnit.HOURS);
        log.info("[Redis] 追加短期记忆缓存成功, key: {}, 当前缓存数量: {}", redisKey, historyMessages.size());
    }

    @SuppressWarnings("SpringJavaAutowiredFieldsWarningInspection")
    @Autowired(required = false) // 由于 web-search.enable 配置项，可以关闭 AiWebSearchClient 的功能，所以这里只能不强制注入
    private AiWebSearchClient webSearchClient;

    @SuppressWarnings("SpringJavaAutowiredFieldsWarningInspection")
    @Autowired(required = false) // 由于 mcp.client.enable 配置项，可以关闭 McpSyncClient 的功能，所以这里只能不强制注入
    private List<McpSyncClient> mcpClients;

    @SuppressWarnings("SpringJavaAutowiredFieldsWarningInspection")
    @Autowired(required = false) // 由于 mcp.client.enable 配置项，可以关闭 McpSyncClient 的功能，所以这里只能不强制注入
    private McpClientCommonProperties mcpClientCommonProperties;

    @Resource
    private ToolCallbackResolver toolCallbackResolver;

    @Resource
    private AiSkillService skillService;

    @Resource
    private com.szb.agent.admin.service.plan.AutonomousReActExecutor autonomousReActExecutor;

    @Resource
    private McpClientManager mcpClientManager;

    @Resource
    private AiMcpServerService mcpServerService;

    @Resource
    private AiGraphService graphService;

    @Resource
    private AiGraphTemplateMapper graphTemplateMapper;

    @Transactional(rollbackFor = Exception.class)
    public AiChatMessageSendRespVO sendMessage(AiChatMessageSendReqVO sendReqVO, Long userId) {
        //  校验对话是否存在，获取对话的配置信息
        // 1.1 校验对话存在
        AiChatConversation conversation = chatConversationService
                .validateChatConversationExists(sendReqVO.getConversationId());
        //  校验对话的所有者是否为当前发送消息的用户，如果不匹配则抛出对话不存在的异常
        if (ObjUtil.notEqual(conversation.getUserId(), userId)) {
            //  抛出聊天对话不存在的业务异常
            throw exception(CHAT_CONVERSATION_NOT_EXISTS);
        }
        // 根据对话ID查询该对话的短期历史聊天消息缓存（未命中则查询 MySQL 填充）
        int maxContexts = conversation.getMaxContexts() != null ? conversation.getMaxContexts() : 10;
        List<AiChatMessage> historyMessages = getShortTermHistory(conversation.getId(), maxContexts);
        //  校验当前对话所配置的模型是否存在且有效
        // 1.2 校验模型
        AiModel model = modalService.validateModel(conversation.getModelId());
        //  根据模型ID获取对应的 Spring AI 聊天客户端实例
        ChatModel chatModel = modalService.getChatModel(model.getId());

        //  根据用户输入的聊天内容以及对话配置，在关联的知识库中进行向量检索以召回相关的知识分段
        // 2.1 知识库召回
        List<AiKnowledgeSegmentSearchRespVO> knowledgeSegments = recallKnowledgeSegment(
                sendReqVO.getContent(), conversation);

        //  判断用户是否启用了联网搜索，且联网搜索客户端不为空，若是则调用搜索客户端对用户问题进行检索
        // 2.2 联网搜索
        AiWebSearchResponse webSearchResponse = Boolean.TRUE.equals(sendReqVO.getUseSearch()) && webSearchClient != null ?
                //  构建联网搜索请求并执行搜索，设置搜索词、启用摘要和返回的网页最大数量
                webSearchClient.search(new AiWebSearchRequest().setQuery(sendReqVO.getContent())
                        .setSummary(true).setCount(WEB_SEARCH_COUNT)) : null;

        //  创建并插入一条表示用户发送的消息记录，保存其内容、附件等相关参数到数据库中
        // 3. 插入 user 发送消息
        AiChatMessage userMessage = createChatMessage(conversation.getId(), null, model,
                userId, conversation.getRoleId(), MessageType.USER, sendReqVO.getContent(), sendReqVO.getUseContext(),
                null, sendReqVO.getAttachmentUrls(), null);

        //  创建并插入一条初始内容为空的表示 AI 助手回复的消息记录，关联用户的消息ID，并保存召回的知识库和搜索结果
        // 4.1 插入 assistant 接收消息
        AiChatMessage assistantMessage = createChatMessage(conversation.getId(), userMessage.getId(), model,
                userId, conversation.getRoleId(), MessageType.ASSISTANT, "", sendReqVO.getUseContext(),
                knowledgeSegments, null, webSearchResponse);

        // 🚀 如果用户显式挂载并触发了工作流，且未开启 Planning 模式，则直接同步驱动工作流执行
        if (sendReqVO.getGraphId() != null && !Boolean.TRUE.equals(sendReqVO.getUsePlan())) {
            return sendWorkflowMessageSync(conversation, userMessage, assistantMessage, maxContexts, sendReqVO, userId);
        }

        //  根据当前对话、历史消息、召回知识、联网搜索结果、模型以及请求参数构建大模型交互所需要的 Prompt 对象
        // 4.2 创建 chat 需要的 Prompt
        Prompt prompt = buildPrompt(conversation, historyMessages, knowledgeSegments, webSearchResponse, model, sendReqVO);
        //  调用大语言模型，并等待同步返回聊天响应结果
        ChatResponse chatResponse = chatModel.call(prompt);

        //  从大语言模型的返回响应中提取出新生成的文本回答内容
        // 4.3 更新响应内容
        String newContent = AiUtils.getChatResponseContent(chatResponse);
        //  从大语言模型的返回响应中提取出思维链/推理过程的内容
        String newReasoningContent = AiUtils.getChatResponseReasoningContent(chatResponse);
        //  将 AI 回复的文本内容和推理过程内容更新到数据库中对应的消息记录中
        chatMessageMapper.updateById(new AiChatMessage().setId(assistantMessage.getId())
                .setContent(newContent).setReasoningContent(newReasoningContent));

        // 更新内存中 assistantMessage 消息对象的实际生成内容
        assistantMessage.setContent(newContent).setReasoningContent(newReasoningContent);
        // 将当前的用户请求消息和助手的回复消息同步追加至 Redis 短期记忆缓存中
        appendToShortTermHistory(conversation.getId(), userMessage, maxContexts);
        appendToShortTermHistory(conversation.getId(), assistantMessage, maxContexts);

        // 异步将问答对提取并向量化写入 Qdrant 长期记忆向量库中
        vectorMemoryService.asyncVectorizeChatPair(userMessage, assistantMessage);
        //  获取知识库分段对应的文档ID集合，并查询这些文档的 ID 到文档实体的映射 Map
        // 4.4 响应结果
        Map<Long, AiKnowledgeDocument> documentMap = knowledgeDocumentService.getKnowledgeDocumentMap(
                convertSet(knowledgeSegments, AiKnowledgeSegmentSearchRespVO::getDocumentId));
        //  将知识库召回的分段转换为响应 VO，并为每个分段设置其所属文档的名称
        List<AiChatMessageRespVO.KnowledgeSegment> segments = BeanUtils.toBean(knowledgeSegments,
                AiChatMessageRespVO.KnowledgeSegment.class, segment -> {
                    //  根据文档ID获取对应的文档实体
                    AiKnowledgeDocument document = documentMap.get(segment.getDocumentId());
                    //  如果文档实体不为空，则设置对应的文档名称，否则设为 null
                    segment.setDocumentName(document != null ? document.getName() : null);
                });
        //  组装并返回发送消息的响应 VO，包含发送的用户消息、接收的助手消息以及检索的网页及知识分段
        return new AiChatMessageSendRespVO()
                //  将用户发送的消息实体转换为消息响应格式
                .setSend(BeanUtils.toBean(userMessage, AiChatMessageSendRespVO.Message.class))
                //  将助手回复的消息实体转换为消息响应格式，并填充最终内容、引用的知识库段以及联网搜索结果列表
                .setReceive(BeanUtils.toBean(assistantMessage, AiChatMessageSendRespVO.Message.class)
                        .setContent(newContent).setSegments(segments)
                        .setWebSearchPages(webSearchResponse != null ? webSearchResponse.getLists() : null));
    }

    @Override
    public Flux<CommonResult<AiChatMessageSendRespVO>> sendChatMessageStream(AiChatMessageSendReqVO sendReqVO,
                                                                             Long userId) {
        //  校验对话是否存在，获取对话的配置信息
        // 1.1 校验对话存在
        AiChatConversation conversation = chatConversationService
                .validateChatConversationExists(sendReqVO.getConversationId());
        //  校验对话的所有者是否为当前发送消息的用户，如果不匹配则抛出对话不存在的异常
        if (ObjUtil.notEqual(conversation.getUserId(), userId)) {
            //  抛出聊天对话不存在的业务异常
            throw exception(CHAT_CONVERSATION_NOT_EXISTS);
        }
        // 根据对话ID查询该对话的短期历史聊天消息缓存（未命中则查询 MySQL 填充）
        int maxContexts = conversation.getMaxContexts() != null ? conversation.getMaxContexts() : 10;
        List<AiChatMessage> historyMessages = getShortTermHistory(conversation.getId(), maxContexts);
        //  校验当前对话所配置的模型是否存在且有效
        // 1.2 校验模型
        AiModel model = modalService.validateModel(conversation.getModelId());
        //  根据模型ID获取对应的 Spring AI 流式聊天客户端实例
        StreamingChatModel chatModel = modalService.getChatModel(model.getId());

        //  根据用户输入的聊天内容以及对话配置，在关联的知识库中进行向量检索以找回相关的知识分段
        // 2.1 知识库找回
        List<AiKnowledgeSegmentSearchRespVO> knowledgeSegments = recallKnowledgeSegment(
                sendReqVO.getContent(), conversation);

        //  判断用户是否启用了联网搜索，且联网搜索客户端不为空，若是则调用搜索客户端对用户问题进行检索
        // 2.2 联网搜索
        AiWebSearchResponse webSearchResponse = Boolean.TRUE.equals(sendReqVO.getUseSearch()) && webSearchClient != null ?
                //  构建联网搜索请求并执行搜索，设置搜索词、启用摘要和返回的网页最大数量
                webSearchClient.search(new AiWebSearchRequest().setQuery(sendReqVO.getContent())
                        .setSummary(true).setCount(WEB_SEARCH_COUNT)) : null;

        //  创建并插入一条表示用户发送的消息记录，保存其内容、附件等相关参数到数据库中
        // 3. 插入 user 发送消息
        AiChatMessage userMessage = createChatMessage(conversation.getId(), null, model,
                userId, conversation.getRoleId(), MessageType.USER, sendReqVO.getContent(), sendReqVO.getUseContext(),
                null, sendReqVO.getAttachmentUrls(), null);

        //  创建并插入一条初始内容为空的表示 AI 助手回复的消息记录，关联用户的消息ID，并保存召回的知识库和搜索结果
        // 4.1 插入 assistant 接收消息
        AiChatMessage assistantMessage = createChatMessage(conversation.getId(), userMessage.getId(), model,
                userId, conversation.getRoleId(), MessageType.ASSISTANT, "", sendReqVO.getUseContext(),
                knowledgeSegments, null, webSearchResponse);

        // 🚀 如果开启了 Planning + ReAct 自主任务执行模式，则交由 AutonomousReActExecutor 驱动多步规划与工具调用
        if (Boolean.TRUE.equals(sendReqVO.getUsePlan()) && autonomousReActExecutor != null) {
            ChatModel syncChatModel = modalService.getChatModel(model.getId());
            return sendAutonomousPlanMessageStream(conversation, historyMessages, knowledgeSegments,
                    webSearchResponse, model, syncChatModel, chatModel, userMessage, assistantMessage, maxContexts, sendReqVO, userId);
        }

        // 🚀 如果未开启 Planning 模式，但用户显式挂载了工作流，则直接由工作流状态机引擎驱动流式执行！
        if (sendReqVO.getGraphId() != null) {
            return sendWorkflowMessageStream(conversation, userMessage, assistantMessage, maxContexts, sendReqVO, userId);
        }

        //  根据当前对话、历史消息、召回知识、联网搜索结果、模型以及请求参数构建大模型交互所需要的 Prompt 对象
        // 4.2 构建 Prompt，并进行调用
        Prompt prompt = buildPrompt(conversation, historyMessages, knowledgeSegments, webSearchResponse, model, sendReqVO);
        //  调用流式聊天模型，获取流式响应的 Flux 对象
        Flux<ChatResponse> streamResponse = chatModel.stream(prompt);

        //  初始化用于拼接完整回复文本内容的 StringBuffer 容器
        // 4.3 流式返回
        StringBuffer contentBuffer = new StringBuffer();
        //  初始化用于拼接思维链推理内容的 StringBuffer 容器
        StringBuffer reasoningContentBuffer = new StringBuffer();

        //  初始化原子布尔值标志，用来防止在流式响应中多次执行知识库和联网搜索的相关初始化操作
        // 防止执行多次知识库和联网搜索
        AtomicBoolean firstExecuteFlag = new AtomicBoolean(true);
        //  初始化原子引用，用于缓存转换后的知识库分段列表
        AtomicReference<List<AiChatMessageRespVO.KnowledgeSegment>> cacheSegments = new AtomicReference<>();
        //  初始化原子引用，用于缓存联网搜索返回的网页结果列表
        AtomicReference<List<AiWebSearchResponse.WebPage>> cacheWebSearchPages = new AtomicReference<>();
        //  通过 map 算子对流式返回的每一个 ChatResponse 分片数据进行处理和转换
        Flux<CommonResult<AiChatMessageSendRespVO>> responseStream = streamResponse.map(chunk -> {
            //  仅在首次接收到流片（即 contentBuffer 还是空的时候）执行知识库和搜索结果的缓存组装
            // 仅首次：返回知识库、联网搜索
            if (StrUtil.isEmpty(contentBuffer)) {
                //  使用 CAS 原子操作，将 firstExecuteFlag 从 true 更新为 false，保证只执行一次
                if (firstExecuteFlag.compareAndSet(true, false)) {
                    //  获取知识库分段对应的文档ID集合，并查询这些文档 of ID 到文档实体的映射 Map
                    // CAS 操作，确保仅执行一次
                    Map<Long, AiKnowledgeDocument> documentMap = knowledgeDocumentService.getKnowledgeDocumentMap(
                            convertSet(knowledgeSegments, AiKnowledgeSegmentSearchRespVO::getDocumentId));
                    //  将知识分段转换为响应 VO，并为每个分段设置其所属文档的名称，然后存入 cacheSegments 中缓存
                    cacheSegments.set(BeanUtils.toBean(knowledgeSegments, AiChatMessageRespVO.KnowledgeSegment.class,
                            segment -> {
                                //  根据文档ID获取对应的文档实体
                                AiKnowledgeDocument document = documentMap.get(segment.getDocumentId());
                                //  如果文档实体不为空，则设置对应的文档名称，否则设为 null
                                segment.setDocumentName(document != null ? document.getName() : null);
                            }));
                    //  如果联网搜索结果不为空，则将其网页列表存入 cacheWebSearchPages 中缓存
                    if (webSearchResponse != null) {
                        //  缓存联网搜索出来的网页列表
                        cacheWebSearchPages.set(webSearchResponse.getLists());
                    }
                }
            }
            //  获取当前数据分片中新生成的聊天文本内容
            // 响应结果
            String newContent = AiUtils.getChatResponseContent(chunk);
            //  获取当前数据分片中新生成的思维链推理内容
            String newReasoningContent = AiUtils.getChatResponseReasoningContent(chunk);
            //  如果新内容不为空，则追加到完整内容 StringBuffer 容器中
            if (StrUtil.isNotEmpty(newContent)) {
                //  追加生成的响应文本
                contentBuffer.append(newContent);
            }
            //  如果新生成的推理内容不为空，则追加到完整推理 StringBuffer 容器中
            if (StrUtil.isNotEmpty(newReasoningContent)) {
                //  追加生成的推理过程内容
                reasoningContentBuffer.append(newReasoningContent);
            }
            //  将本次分片转换封装为 CommonResult 返回，包含当前分片的内容、推理过程以及之前缓存好的知识库与网页结果
            return success(new AiChatMessageSendRespVO()
                    //  将用户发送的消息实体转换为消息响应格式
                    .setSend(BeanUtils.toBean(userMessage, AiChatMessageSendRespVO.Message.class))
                    //  将助手回复的消息实体转换为消息响应格式，并填充当前分片文本内容、推理过程内容、知识分段 and 搜索网页结果
                    .setReceive(BeanUtils.toBean(assistantMessage, AiChatMessageSendRespVO.Message.class)
                            //  避免 newContent 为 null，确保为字符串
                            .setContent(StrUtil.nullToDefault(newContent, "")) // 避免 null 的 情况
                            //  避免 newReasoningContent 为 null，确保为字符串
                            .setReasoningContent(StrUtil.nullToDefault(newReasoningContent, "")) // 避免 null 的 情况
                            //  设置缓存好的知识库关联分段列表
                            .setSegments(cacheSegments.get()).setWebSearchPages(cacheWebSearchPages.get()))); // 知识库 + 联网搜索
        }).doOnComplete(() -> {
            //  流式传输正常结束时，将最终拼接好的完整聊天内容和推理内容批量更新更新至数据库中
            chatMessageMapper.updateById(
                    new AiChatMessage().setId(assistantMessage.getId()).setContent(contentBuffer.toString())
                            .setReasoningContent(reasoningContentBuffer.toString()));

            // 更新内存中 assistantMessage 消息对象的实际生成内容
            assistantMessage.setContent(contentBuffer.toString()).setReasoningContent(reasoningContentBuffer.toString());
            // 将当前的用户请求消息和助手的回复消息同步追加至 Redis 短期记忆缓存中
            appendToShortTermHistory(conversation.getId(), userMessage, maxContexts);
            appendToShortTermHistory(conversation.getId(), assistantMessage, maxContexts);

            // 异步将问答对提取并向量化写入 Qdrant 长期记忆向量库中
            vectorMemoryService.asyncVectorizeChatPair(userMessage, assistantMessage);
        }).doOnError(throwable -> {
            //  流式传输发生异常时，记录错误日志，包含用户ID、请求参数以及异常堆栈
            log.error("[sendChatMessageStream][userId({}) sendReqVO({}) 发生异常]", userId, sendReqVO, throwable);
            //  如果当前 contentBuffer 中已经有拼接的内容，则将其作为未完结的响应更新至数据库中
            // 如果有内容，则更新内容
            if (StrUtil.isNotEmpty(contentBuffer)) {
                //  将异常中断前已生成的内容更新保存到数据库中
                chatMessageMapper.updateById(new AiChatMessage().setId(assistantMessage.getId())
                        .setContent(contentBuffer.toString()).setReasoningContent(reasoningContentBuffer.toString()));
            } else {
                //  如果流式响应刚开始就抛出异常且没有生成任何内容，则将之前创建的空回复消息记录从数据库中物理删除
                // 否则，则进行删除
                chatMessageMapper.deleteById(assistantMessage.getId());
            }
        }).doOnCancel(() -> {
            //  当用户主动取消/中断流式请求时，记录提示日志
            log.info("[sendChatMessageStream][userId({}) sendReqVO({}) 取消请求]", userId, sendReqVO);
            //  如果当前 contentBuffer 中已经有拼接的内容，则将已生成的内容保存到数据库中
            // 如果有内容，则更新内容
            if (StrUtil.isNotEmpty(contentBuffer)) {
                //  将用户取消前已生成的内容更新保存到数据库中
                chatMessageMapper.updateById(new AiChatMessage().setId(assistantMessage.getId())
                        .setContent(contentBuffer.toString()).setReasoningContent(reasoningContentBuffer.toString()));
            } else {
                //  如果用户在生成任何内容前取消，则将这条助手的消息记录从数据库中删除
                // 否则，则进行删除
                chatMessageMapper.deleteById(assistantMessage.getId());
            }
        }).onErrorResume(error -> Flux.just(error(ErrorCodeConstants.CHAT_STREAM_ERROR))); //  发生任何异常时，恢复为一个包含聊天流式错误信息的 Flux

        // 挂载 15s 心跳保活脉冲，防止长耗时推理时 Nginx / 网关代理闲置超时掐断长连接
        return ReactiveStreamUtils.attachKeepAlivePing(
                responseStream,
                java.time.Duration.ofSeconds(15),
                () -> success(new AiChatMessageSendRespVO()
                        .setSend(BeanUtils.toBean(userMessage, AiChatMessageSendRespVO.Message.class))
                        .setReceive(BeanUtils.toBean(assistantMessage, AiChatMessageSendRespVO.Message.class)
                                .setContent("")
                                .setReasoningContent("")))
        );
    }

    private List<AiKnowledgeSegmentSearchRespVO> recallKnowledgeSegment(String content,
                                                                        AiChatConversation conversation) {
        //  判断对话对象或者对话对应的角色ID是否为空，若为空则直接返回空列表
        // 1. 查询聊天角色
        if (conversation == null || conversation.getRoleId() == null) {
            //  返回空列表，不进行任何检索
            return Collections.emptyList();
        }
        //  根据角色ID查询对应的 AI 聊天角色信息
        AiChatRole role = chatRoleService.getChatRole(conversation.getRoleId());
        //  判断角色是否存在，以及该角色关联的知识库ID集合是否为空，若为空则直接返回空列表
        if (role == null || CollUtil.isEmpty(role.getKnowledgeIds())) {
            //  返回空列表，说明该角色没有绑定任何知识库
            return Collections.emptyList();
        }

        //  初始化一个用于存放所有召回知识分段的列表容器
        // 2. 遍历召回
        List<AiKnowledgeSegmentSearchRespVO> knowledgeSegments = new ArrayList<>();
        //  遍历该角色关联的每一个知识库ID
        for (Long knowledgeId : role.getKnowledgeIds()) {
            //  调用知识库分段服务，根据当前用户的问题内容和知识库ID进行语义检索，并将检索到的分段全部添加到结果列表中
            knowledgeSegments.addAll(knowledgeSegmentService.searchKnowledgeSegment(new AiKnowledgeSegmentSearchReqVO()
                    .setKnowledgeId(knowledgeId).setContent(content)));
        }
        //  返回召回的所有知识库分段结果
        return knowledgeSegments;
    }

    private Prompt buildPrompt(AiChatConversation conversation, List<AiChatMessage> messages,
                               List<AiKnowledgeSegmentSearchRespVO> knowledgeSegments,
                               AiWebSearchResponse webSearchResponse,
                               AiModel model, AiChatMessageSendReqVO sendReqVO) {
        //  初始化存储所有对话消息（包括系统消息、上下文历史消息、当前用户消息等）的列表容器
        List<Message> chatMessages = new ArrayList<>();
        //  判断对话是否配置了系统提示词（角色设定），如果不为空则作为 SystemMessage 添加到消息列表中
        // 1.1 System Context 角色设定
        if (StrUtil.isNotBlank(conversation.getSystemMessage())) {
            //  创建 SystemMessage 实例并加入消息列表
            chatMessages.add(new SystemMessage(conversation.getSystemMessage()));
        }

        //  过滤出符合最大上下文数量限制且关联的聊天消息作为本次请求的上下文历史消息
        // 1.2 历史 history message 历史消息
        List<AiChatMessage> contextMessages = filterContextMessages(messages, conversation, sendReqVO);
        //  遍历符合条件的上下文消息，将其封装并添加到消息列表中
        contextMessages.forEach(message -> {
            //  根据消息类型（USER/ASSISTANT）和内容构建 Spring AI Message 对象并加入消息列表
            chatMessages.add(AiUtils.buildMessage(message.getType(), message.getContent()));
            //  根据消息中的附件 URLs 构建表示附件内容的 UserMessage
            UserMessage attachmentUserMessage = buildAttachmentUserMessage(message.getAttachmentUrls());
            //  如果附件消息构建成功（不为空），则也作为上下文的一部分添加到消息列表中
            if (attachmentUserMessage != null) {
                //  将附件的 UserMessage 添加到消息列表
                chatMessages.add(attachmentUserMessage);
            }
            // TODO 历史的知识库；历史的搜索，要不要拼接？
        });

        //  创建并添加当前用户最新发送的内容作为 UserMessage
        // 1.3 当前 user message 新发送消息
        chatMessages.add(new UserMessage(sendReqVO.getContent()));

        //  判断召回的知识库分段是否不为空，若不为空则组装知识库参考信息并添加
        // 1.4 知识库，通过 UserMessage 实现
        if (CollUtil.isNotEmpty(knowledgeSegments)) {
            //  将各个知识分段的内容用 <Reference> 标签包裹起来，并使用换行符进行拼接
            String reference = knowledgeSegments.stream()
                    .map(segment -> "<Reference>" + segment.getContent() + "</Reference>")
                    .collect(Collectors.joining("\n\n"));
            //  按照知识库消息模板格式化拼接好的内容，并作为 UserMessage 添加到消息列表中
            chatMessages.add(new UserMessage(String.format(KNOWLEDGE_USER_MESSAGE_TEMPLATE, reference)));
        }

        //  判断联网搜索结果及网页列表是否不为空，若不为空则组装网页参考信息并添加
        // 1.5 联网搜索，通过 UserMessage 实现
        if (webSearchResponse != null && CollUtil.isNotEmpty(webSearchResponse.getLists())) {
            //  遍历所有搜索到的网页，并使用 <WebSearch> 标签进行包裹和属性标识，提取其摘要或片段内容并进行换行拼接
            String webSearch = webSearchResponse.getLists().stream()
                    .map(page -> {
                        //  获取并格式化网页摘要，如果摘要不为空则格式化为 Summary 部分
                        String summary = StrUtil.isNotEmpty(page.getSummary()) ?
                                "\nSummary: " + page.getSummary() : "";
                        //  返回带有 title 和 url 属性的 WebSearch 标记 XML 块，内容默认为摘要，无摘要则使用 snippet
                        return "<WebSearch title=\"" + page.getTitle() + "\" url=\"" + page.getUrl() + "\">"
                                + StrUtil.blankToDefault(page.getSummary(), page.getSnippet()) + "</WebSearch>";
                    })
                    .collect(Collectors.joining("\n\n"));
            //  按照搜索模板格式化联网搜索数据，并作为 UserMessage 添加到消息列表中
            chatMessages.add(new UserMessage(String.format(WEB_SEARCH_USER_MESSAGE_TEMPLATE, webSearch)));
        }

        //  判断本次发送的消息是否附带了附件，若是则构建当前消息的附件内容并添加
        // 1.6 附件，通过 UserMessage 实现
        if (CollUtil.isNotEmpty(sendReqVO.getAttachmentUrls())) {
            //  根据当前的附件 URLs 列表构建附件形式的 UserMessage
            UserMessage attachmentUserMessage = buildAttachmentUserMessage(sendReqVO.getAttachmentUrls());
            //  如果构建的附件消息不为空，则添加到消息列表中
            if (attachmentUserMessage != null) {
                //  将附件 UserMessage 存入消息队列
                chatMessages.add(attachmentUserMessage);
            }
        }

        //  根据角色ID获取该角色所关联的所有工具回调方法列表 (接入 Skill RAG 意图降噪)
        // 2.1 查询 tool 工具
        List<ToolCallback> toolCallbacks = getToolCallbackListByRoleId(conversation.getRoleId(), sendReqVO.getContent());
        //  如果工具回调列表不为空，则构建通用的工具上下文（如携带当前用户 ID），否则返回空 Map
        Map<String, Object> toolContext = CollUtil.isNotEmpty(toolCallbacks) ?
                AiUtils.buildCommonToolContext(conversation.getUserId(), conversation.getId())
                : Map.of();
        //  校验并获取平台枚举值，用于构建具体的 ChatOptions
        // 2.2 构建 ChatOptions 对象
        AiPlatformEnum platform = AiPlatformEnum.validatePlatform(model.getPlatform());
        //  组装各配置项（平台、模型名称、温度、最大 Token 限制、工具回调列表、上下文和是否开启深度思考）构建 ChatOptions 配置对象
        ChatOptions chatOptions = AiUtils.buildChatOptions(platform, model.getModel(),
                conversation.getTemperature(), conversation.getMaxTokens(),
                toolCallbacks, toolContext, sendReqVO.getUseReasoning());
        //  将整合完毕的消息列表和大模型配置参数封装进 Prompt 对象并返回
        return new Prompt(chatMessages, chatOptions);
    }

    private List<ToolCallback> getToolCallbackListByRoleId(Long roleId) {
        return getToolCallbackListByRoleId(roleId, null);
    }

    private List<ToolCallback> getToolCallbackListByRoleId(Long roleId, String userQuery) {
        //  判断传入的角色ID是否为空，若为空则直接返回 null
        if (roleId == null) {
            //  返回空
            return null;
        }
        //  根据角色ID查询对应的角色对象
        AiChatRole chatRole = chatRoleService.getChatRole(roleId);
        //  判断角色是否存在，若不存在则直接返回 null
        if (chatRole == null) {
            //  返回空
            return null;
        }
        //  初始化用于存储解析后所有工具回调对象的列表容器
        List<ToolCallback> toolCallbacks = new ArrayList<>();
        //  第一步：处理角色关联的普通工具
        // 1. 通过 toolIds
        if (CollUtil.isNotEmpty(chatRole.getToolIds())) {
            //  根据工具 ID 列表批量获取工具实体，并提取出所有的工具名称集合
            Set<String> toolNames = convertSet(toolService.getToolList(chatRole.getToolIds()), AiTool::getName);
            //  遍历工具名称，利用 ToolCallbackResolver 解析为 Spring AI 的 ToolCallback 并添加到列表中
            toolNames.forEach(toolName -> {
                //  解析具体名称对应的工具回调
                ToolCallback toolCallback = toolCallbackResolver.resolve(toolName);
                //  如果解析到了工具回调，则添加到回调列表中
                if (toolCallback != null) {
                    //  添加工具回调
                    toolCallbacks.add(toolCallback);
                }
            });
        }
        //  第二步：处理角色关联的 MCP (Model Context Protocol) 客户端工具
        appendMcpToolCallbacks(toolCallbacks, chatRole);
        //  第三步：强制添加系统的长期记忆回溯工具
        ToolCallback historyMemoryTool = toolCallbackResolver.resolve("query_historical_conversations");
        if (historyMemoryTool != null) {
            toolCallbacks.add(historyMemoryTool);
        }
        ToolCallback semanticMemoryTool = toolCallbackResolver.resolve("query_history_by_semantic");
        if (semanticMemoryTool != null) {
            toolCallbacks.add(semanticMemoryTool);
        }

        //  第四步：动态整合启用中的 AI 技能 (Skills，支持角色白名单与 Skill RAG 意图检索降噪)
        if (skillService != null) {
            List<AiSkill> activeSkills;
            if (CollUtil.isNotEmpty(chatRole.getSkillIds())) {
                // 若当前角色显式配置了专属技能列表，则限定在该角色的技能集合内
                java.util.Set<Long> allowedSkillIds = new java.util.HashSet<>(chatRole.getSkillIds());
                if (StrUtil.isNotBlank(userQuery)) {
                    activeSkills = skillService.searchSkillsByRag(userQuery, 5).stream()
                            .filter(s -> allowedSkillIds.contains(s.getId()))
                            .toList();
                    if (CollUtil.isEmpty(activeSkills)) {
                        activeSkills = skillService.getSkillListByStatus(CommonStatusEnum.ENABLE.getStatus()).stream()
                                .filter(s -> allowedSkillIds.contains(s.getId()))
                                .toList();
                    }
                } else {
                    activeSkills = skillService.getSkillListByStatus(CommonStatusEnum.ENABLE.getStatus()).stream()
                            .filter(s -> allowedSkillIds.contains(s.getId()))
                            .toList();
                }
            } else {
                // 若角色未显式限制技能，则全局按用户输入意图召回 Top 5 技能
                if (StrUtil.isNotBlank(userQuery)) {
                    activeSkills = skillService.searchSkillsByRag(userQuery, 5);
                } else {
                    activeSkills = skillService.getSkillListByStatus(CommonStatusEnum.ENABLE.getStatus());
                }
            }
            if (CollUtil.isNotEmpty(activeSkills)) {
                activeSkills.forEach(skill -> {
                    ToolCallback skillCallback = skillService.buildSkillToolCallback(skill);
                    if (skillCallback != null) {
                        toolCallbacks.add(skillCallback);
                    }
                });
            }
        }

        //  第五步：按工具名称进行全局去重，避免普通工具、MCP工具、系统记忆工具、Skill等因同名导致 Spring AI 抛出异常
        Map<String, ToolCallback> uniqueToolCallbackMap = new LinkedHashMap<>();
        for (ToolCallback callback : toolCallbacks) {
            if (callback != null) {
                callback.getToolDefinition();
                if (StrUtil.isNotBlank(callback.getToolDefinition().name())) {
                    uniqueToolCallbackMap.putIfAbsent(callback.getToolDefinition().name(), callback);
                }
            }
        }

        //  返回解析并去重后的所有工具回调列表
        return new ArrayList<>(uniqueToolCallbackMap.values());
    }

    /**
     * 核心路由方法：依据角色配置动态过滤 MCP 客户端，并转换为 Spring AI ToolCallback
     *
     * @param toolCallbacks 工具回调收集列表
     * @param chatRole      当前智能体角色
     */
    private void appendMcpToolCallbacks(List<ToolCallback> toolCallbacks, AiChatRole chatRole) {
        if (chatRole == null) {
            return;
        }

        // 1. 兼容模式：加载静态 YAML 配置声明的 MCP Client (mcpClientNames)
        if (CollUtil.isNotEmpty(mcpClients) && CollUtil.isNotEmpty(chatRole.getMcpClientNames())) {
            String clientPrefix = (mcpClientCommonProperties != null && StrUtil.isNotBlank(mcpClientCommonProperties.getName()))
                    ? mcpClientCommonProperties.getName() : "agent-admin";

            chatRole.getMcpClientNames().forEach(mcpClientName -> {
                String finalMcpClientName = clientPrefix + " - " + mcpClientName;

                mcpClients.forEach(mcpClient -> {
                    if (mcpClient == null || mcpClient.getClientInfo() == null) {
                        return;
                    }
                    String currentClientName = mcpClient.getClientInfo().name();
                    boolean matched = ObjUtil.equal(currentClientName, finalMcpClientName)
                            || ObjUtil.equal(currentClientName, mcpClientName)
                            || (currentClientName != null && currentClientName.endsWith(mcpClientName));
                    if (!matched) {
                        return;
                    }

                    try {
                        SyncMcpToolCallbackProvider toolCallbackProvider = SyncMcpToolCallbackProvider.builder()
                                .mcpClients(mcpClient)
                                .build();

                        ToolCallback[] mcpToolCallbacks = toolCallbackProvider.getToolCallbacks();
                        CollUtil.addAll(toolCallbacks, mcpToolCallbacks);
                        log.info("角色 [id={}] 成功装配静态 MCP 客户端 [{}], 注入工具数: {}",
                                chatRole.getId(), currentClientName, mcpToolCallbacks.length);
                    } catch (Exception e) {
                        log.error("[appendMcpToolCallbacks] 加载静态 MCP 客户端 [{}] 工具失败: {}", currentClientName, e.getMessage());
                    }
                });
            });
        }

        // 2. 现代模式：动态加载通过后台配置的 MCP Server (mcpServerIds)
        if (CollUtil.isNotEmpty(chatRole.getMcpServerIds()) && mcpServerService != null && mcpClientManager != null) {
            try {
                List<AiMcpServer> dynamicServers = mcpServerService.getMcpServerListByIds(chatRole.getMcpServerIds());
                if (CollUtil.isNotEmpty(dynamicServers)) {
                    List<ToolCallback> dynamicCallbacks = mcpClientManager.getToolCallbacks(dynamicServers);
                    if (CollUtil.isNotEmpty(dynamicCallbacks)) {
                        CollUtil.addAll(toolCallbacks, dynamicCallbacks);
                        log.info("角色 [id={}] 成功装配动态 MCP 服务, 数量: {}, 注入工具数: {}",
                                chatRole.getId(), dynamicServers.size(), dynamicCallbacks.size());
                    }
                }
            } catch (Exception e) {
                log.error("[appendMcpToolCallbacks] 动态装配 MCP 服务工具失败，执行安全降级: {}", e.getMessage(), e);
            }
        }
    }

    /**
     * 从历史消息中，获得倒序的 n 组消息作为消息上下文
     * <p>
     * n 组：指的是 user + assistant 形成一组
     *
     * @param messages     消息列表
     * @param conversation 对话
     * @param sendReqVO    发送请求
     * @return 消息上下文
     */
    private List<AiChatMessage> filterContextMessages(List<AiChatMessage> messages,
                                                      AiChatConversation conversation,
                                                      AiChatMessageSendReqVO sendReqVO) {
        //  判断对话配置中是否没有设置最大上下文组数限制，或者本次发送请求选择不携带上下文，如果是则直接返回空列表
        if (conversation.getMaxContexts() == null || ObjUtil.notEqual(sendReqVO.getUseContext(), Boolean.TRUE)) {
            //  返回空的历史消息上下文
            return Collections.emptyList();
        }
        //  创建一个用于存储上下文消息的列表，初始容量为最大组数限制的 2 倍（因为每组包含 user 和 assistant 两个消息）
        List<AiChatMessage> contextMessages = new ArrayList<>(conversation.getMaxContexts() * 2);
        //  从历史消息列表的最后一个元素开始，逆序向前遍历
        for (int i = messages.size() - 1; i >= 0; i--) {
            //  获取当前的聊天消息，由于是倒序遍历，通常最先获取到的是 AI 助手回复的消息
            AiChatMessage assistantMessage = CollUtil.get(messages, i);
            //  校验 AI 消息是否为空，或其关联的回复消息 ID (replyId) 是否为空，若是则跳过（表示此消息无法配对）
            if (assistantMessage == null || assistantMessage.getReplyId() == null) {
                //  跳过不合格的记录
                continue;
            }
            //  获取 AI 回复消息的前一条消息，按照插入逻辑，一般即为与之配对的用户消息
            AiChatMessage userMessage = CollUtil.get(messages, i - 1);
            //  校验用户消息是否存在，且其 ID 是否与 AI 消息的回复 ID 匹配，同时确保 AI 消息内容不为空，若有不匹配则跳过
            if (userMessage == null
                    || ObjUtil.notEqual(assistantMessage.getReplyId(), userMessage.getId())
                    || StrUtil.isEmpty(assistantMessage.getContent())) {
                //  跳过不匹配或者为空的上下文消息组
                continue;
            }
            //  将 AI 回复消息添加到结果列表中（注意由于倒序遍历，添加后顺序需要反转）
            // 由于后续要 reverse 反转，所以先添加 assistantMessage
            contextMessages.add(assistantMessage);
            //  将配对的用户消息也添加到结果列表中
            contextMessages.add(userMessage);
            //  如果收集到的上下文消息数量已经达到了最大上下文限制的 2 倍，则退出循环停止收集
            // 超过最大上下文，结束
            if (contextMessages.size() >= conversation.getMaxContexts() * 2) {
                //  达到上限，跳出循环
                break;
            }
        }
        //  将反向收集的消息列表整体翻转，恢复成正常的时间先后顺序
        Collections.reverse(contextMessages);
        //  返回过滤及排序完毕的上下文消息列表
        return contextMessages;
    }

    private UserMessage buildAttachmentUserMessage(List<String> attachmentUrls) {
        //  判断传入的附件链接列表是否为空，若为空则直接返回 null
        if (CollUtil.isEmpty(attachmentUrls)) {
            //  返回空
            return null;
        }
        //  创建一个 LinkedHashMap 来存储附件文件名到附件解析内容的映射，并初始化其预期大小为附件列表长度
        // 读取文件内容
        Map<String, String> attachmentContents = Maps.newLinkedHashMapWithExpectedSize(attachmentUrls.size());
        //  循环遍历每一个附件 URL 地址
        for (String attachmentUrl : attachmentUrls) {
            //  使用 try-catch 块捕获处理单个文件时的异常，避免单个文件处理失败导致整个流程中断
            try {
                //  通过 Hutool 工具类提取 URL 链接中的文件名
                String name = FileNameUtil.getName(attachmentUrl);
                //  根据文件名获取文件的 MIME 类型，以此来判定文件是图片还是普通文本
                String mineType = FileTypeUtils.getMineType(name);
                //  定义存储解析后文本内容的字符串变量
                String content;
                //  判断该文件是否属于图片文件类型
                if (FileTypeUtils.isImage(mineType)) {
                    //  如果是图片，则调用 HttpUtil 下载该图片的二进制字节数组
                    // 特殊：图片则转为 Base64
                    byte[] bytes = HttpUtil.downloadBytes(attachmentUrl);
                    //  将下载的二进制字节数组进行 Base64 编码，转换为文本字符串
                    content = Base64.encode(bytes);
                } else {
                    //  如果是普通文本或文档，则调用知识库文档服务读取 URL 路径指向的文件文本内容
                    content = knowledgeDocumentService.readUrl(attachmentUrl);
                }
                //  如果解析出的附件内容不为空，则将文件名和文件内容以键值对形式放入 Map 容器中
                if (StrUtil.isNotEmpty(content)) {
                    //  将文件名和内容存入 Map 中
                    attachmentContents.put(name, content);
                }
            } catch (Exception e) {
                //  打印读取附件异常的错误日志，并继续循环处理后续附件
                log.error("[buildAttachmentUserMessage][读取附件({}) 发生异常]", attachmentUrl, e);
            }
        }
        //  遍历完所有附件后，如果可识别解析的附件内容 Map 为空，则直接返回 null
        if (CollUtil.isEmpty(attachmentContents)) {
            //  返回空
            return null;
        }

        //  将解析成功的附件内容遍历，并使用 <Attachment> 标签对文件内容进行包裹，记录文件名属性，最后用双换行符拼接
        // 拼接 UserMessage 消息
        String attachment = attachmentContents.entrySet().stream()
                .map(entry -> "<Attachment name=\"" + entry.getKey() + "\">" + entry.getValue() + "</Attachment>")
                .collect(Collectors.joining("\n\n"));
        //  根据附件用户消息模版格式化拼接好的内容，组装并返回一个 UserMessage 对象
        return new UserMessage(String.format(Attachment_USER_MESSAGE_TEMPLATE, attachment));
    }

    private AiChatMessage createChatMessage(Long conversationId, Long replyId,
                                            AiModel model, Long userId, Long roleId,
                                            MessageType messageType, String content, Boolean useContext,
                                            List<AiKnowledgeSegmentSearchRespVO> knowledgeSegments,
                                            List<String> attachmentUrls,
                                            AiWebSearchResponse webSearchResponse) {
        //  初始化一个新的聊天消息实体，并设置对话ID、回复消息ID、模型标识名称、模型ID、用户ID、角色ID、消息类型、内容以及是否使用上下文和附件链接列表等属性
        AiChatMessage message = new AiChatMessage().setConversationId(conversationId).setReplyId(replyId)
                .setModel(model.getModel()).setModelId(model.getId()).setUserId(userId).setRoleId(roleId)
                .setType(messageType.getValue()).setContent(content).setUseContext(useContext)
                //  使用雪花算法生成唯一的业务消息编码
                .setCode(cn.hutool.core.util.IdUtil.getSnowflakeNextIdStr())
                //  将召回的知识库分段对象列表转换为其对应的分段ID列表，并存入消息实体中
                .setSegmentIds(convertList(knowledgeSegments, AiKnowledgeSegmentSearchRespVO::getId))
                //  设置消息附件的链接地址
                .setAttachmentUrls(attachmentUrls);
        //  判断联网搜索响应是否不为空，如果不为空，则将搜索到的网页结果列表存入消息实体中
        if (webSearchResponse != null) {
            //  设置消息实体中的网页搜索列表字段
            message.setWebSearchPages(webSearchResponse.getLists());
        }
        //  设置当前消息记录的创建时间为系统的当前本地时间
        message.setCreateTime(LocalDateTime.now());
        //  调用数据库 mapper，将新组装的消息实体记录插入到数据库中
        chatMessageMapper.insert(message);
        //  返回插入成功后的消息实体对象
        return message;
    }

    @Override
    public List<AiChatMessage> getChatMessageListByConversationId(Long conversationId) {
        //  调用数据库 mapper 的接口，根据对话ID查询该对话下所有的聊天消息列表并返回
        return chatMessageMapper.selectListByConversationId(conversationId);
    }

    @Override
    public void deleteChatMessage(Long id, Long userId) {
        //  根据消息ID查询数据库中对应的消息记录
        // 1. 校验消息存在
        AiChatMessage message = chatMessageMapper.selectById(id);
        //  校验消息是否存在，以及消息的所属用户ID是否等于当前操作的用户ID，若不匹配则抛出异常
        if (message == null || ObjUtil.notEqual(message.getUserId(), userId)) {
            //  抛出消息不存在的业务异常
            throw exception(CHAT_MESSAGE_NOT_EXIST);
        }
        //  执行删除操作，在数据库中根据消息ID删除该条聊天消息记录
        // 2. 执行删除
        chatMessageMapper.deleteById(id);
    }

    @Override
    public void deleteChatMessageByConversationId(Long conversationId, Long userId) {
        //  根据对话ID查询该对话下的所有聊天消息记录
        // 1. 校验消息存在
        List<AiChatMessage> messages = chatMessageMapper.selectListByConversationId(conversationId);
        //  校验消息列表是否为空，或者列表中第一条消息的用户ID是否与当前操作的用户ID不一致，若满足则抛出异常
        if (CollUtil.isEmpty(messages) || ObjUtil.notEqual(messages.get(0).getUserId(), userId)) {
            //  抛出消息不存在的业务异常
            throw exception(CHAT_MESSAGE_NOT_EXIST);
        }
        //  执行批量删除，根据消息列表中所有消息的 ID 集合从数据库中物理删除这些消息记录
        // 2. 执行删除
        chatMessageMapper.deleteByIds(convertList(messages, AiChatMessage::getId));
    }

    @Override
    public void deleteChatMessageByAdmin(Long id) {
        //  根据消息ID在数据库中查询对应的消息记录
        // 1. 校验消息存在
        AiChatMessage message = chatMessageMapper.selectById(id);
        //  校验消息是否存在，若为空则直接抛出消息不存在的业务异常
        if (message == null) {
            //  抛出消息不存在的业务异常
            throw exception(CHAT_MESSAGE_NOT_EXIST);
        }
        //  管理员直接执行物理删除，根据消息ID在数据库中删除该消息
        // 2. 执行删除
        chatMessageMapper.deleteById(id);
    }

    @Override
    public Map<Long, Integer> getChatMessageCountMap(Collection<Long> conversationIds) {
        //  调用数据库 mapper 层接口，批量统计并返回多个对话 ID 对应的消息数量映射 Map
        return chatMessageMapper.selectCountMapByConversationId(conversationIds);
    }

    @Override
    public PageResult<AiChatMessage> getChatMessagePage(AiChatMessagePageReqVO pageReqVO) {
        //  调用数据库 mapper 层分页查询接口，根据分页请求参数 pageReqVO 查询并返回消息的分页结果
        return chatMessageMapper.selectPage(pageReqVO);
    }

    @Override
    public Long saveChatMessage(AiChatMessageSaveReqVo saveReqVo) {
        //  使用 Bean 拷贝工具，将保存请求 VO 属性复制并转换为 AiChatMessage 实体对象
        AiChatMessage message = BeanUtils.toBean(saveReqVo, AiChatMessage.class);
        //  设置聊天消息实体的创建时间为系统当前本地时间
        message.setCreateTime(LocalDateTime.now());
        //  调用数据库 mapper 接口，将消息实体插入到数据库中
        chatMessageMapper.insert(message);
        //  返回新增成功的聊天消息的主键 ID
        return message.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void completeChatMessage(Long messageId, String content, String reasoningContent) {
        //  调用数据库 mapper 接口，根据消息 ID 更新该消息的最终回答文本内容和推理过程内容
        chatMessageMapper.updateById(
                new AiChatMessage().setId(messageId).setContent(content).setReasoningContent(reasoningContent)
        );
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void failChatMessage(Long messageId, String content, String reasoningContent) {
        //  如果传入的失败回复文本内容不为空（说明已经生成了一部分内容，需要保存这部分半成品）
        if (StrUtil.isNotEmpty(content)) {
            //  更新数据库中该消息记录的内容和推理过程内容为当前已经生成的内容
            chatMessageMapper.updateById(
                    new AiChatMessage().setId(messageId).setContent(content).setReasoningContent(reasoningContent)
            );
        } else {
            //  如果没有生成任何内容（例如刚开始呼叫大模型就遭遇网络超时），则直接从数据库中物理删除该条空的消息记录
            chatMessageMapper.deleteById(messageId);
        }
    }

    /**
     * 驱动外层 Planning + 内层 ReAct 自主任务执行流，并将流式进度与最终报告持久化到数据库与三层记忆
     */
    private Flux<CommonResult<AiChatMessageSendRespVO>> sendAutonomousPlanMessageStream(
            AiChatConversation conversation,
            List<AiChatMessage> historyMessages,
            List<AiKnowledgeSegmentSearchRespVO> knowledgeSegments,
            AiWebSearchResponse webSearchResponse,
            AiModel model,
            ChatModel syncChatModel,
            StreamingChatModel streamingChatModel,
            AiChatMessage userMessage,
            AiChatMessage assistantMessage,
            int maxContexts,
            AiChatMessageSendReqVO sendReqVO,
            Long userId) {

        // 1. 组装短期记忆 + RAG 知识库 + 联网搜索背景
        StringBuilder contextBuilder = new StringBuilder();
        List<AiChatMessage> contextMessages = filterContextMessages(historyMessages, conversation, sendReqVO);
        if (CollUtil.isNotEmpty(contextMessages)) {
            contextBuilder.append("【近期对话上下文】：\n");
            for (AiChatMessage msg : contextMessages) {
                contextBuilder.append(msg.getType()).append(": ").append(msg.getContent()).append("\n");
            }
            contextBuilder.append("\n");
        }
        if (CollUtil.isNotEmpty(knowledgeSegments)) {
            contextBuilder.append("【RAG 知识库参考片段】：\n");
            for (AiKnowledgeSegmentSearchRespVO seg : knowledgeSegments) {
                contextBuilder.append("- ").append(seg.getContent()).append("\n");
            }
            contextBuilder.append("\n");
        }
        if (webSearchResponse != null && CollUtil.isNotEmpty(webSearchResponse.getLists())) {
            contextBuilder.append("【联网搜索参考】：\n");
            for (AiWebSearchResponse.WebPage page : webSearchResponse.getLists()) {
                contextBuilder.append("- ").append(page.getTitle()).append(": ")
                        .append(StrUtil.blankToDefault(page.getSummary(), page.getSnippet())).append("\n");
            }
        }

        // 2. 获取角色绑定的全部 ReAct 工具回调 (含 @Tool、MCP、记忆工具、以及经过 Skill RAG 意图过滤的 Skills)
        List<ToolCallback> toolCallbacks = getToolCallbackListByRoleId(conversation.getRoleId(), sendReqVO.getContent());
        // 🚀 如果用户显式挂载了工作流 (graphId != null)，将其封装为超级工具注入 Planning 规划大脑中！
        if (sendReqVO.getGraphId() != null) {
            ToolCallback workflowTool = buildWorkflowToolCallback(sendReqVO.getGraphId(), userId);
            if (workflowTool != null) {
                toolCallbacks.add(workflowTool);
                log.info("[sendAutonomousPlanMessageStream] Planning 模式成功装配指定工作流超级工具: graphId={}", sendReqVO.getGraphId());
            }
        }
        Map<String, Object> toolContext = CollUtil.isNotEmpty(toolCallbacks) ?
                AiUtils.buildCommonToolContext(conversation.getUserId(), conversation.getId())
                : Map.of();
        AiPlatformEnum platform = AiPlatformEnum.validatePlatform(model.getPlatform());
        ChatOptions toolChatOptions = AiUtils.buildChatOptions(platform, model.getModel(),
                conversation.getTemperature(), conversation.getMaxTokens(),
                toolCallbacks, toolContext, sendReqVO.getUseReasoning());

        // 3. 启动 AutonomousReActExecutor 流
        Flux<String> planTextStream = autonomousReActExecutor.executeAutonomousStreamWithCallbacks(
                sendReqVO.getContent(),
                conversation.getSystemMessage(),
                contextBuilder.toString(),
                toolCallbacks,
                toolChatOptions,
                syncChatModel,
                streamingChatModel
        );

        StringBuffer contentBuffer = new StringBuffer();
        AtomicBoolean firstExecuteFlag = new AtomicBoolean(true);
        AtomicReference<List<AiChatMessageRespVO.KnowledgeSegment>> cacheSegments = new AtomicReference<>();
        AtomicReference<List<AiWebSearchResponse.WebPage>> cacheWebSearchPages = new AtomicReference<>();

//        Flux<CommonResult<AiChatMessageSendRespVO>> responseStream =
        return planTextStream.map(chunk -> {
            if (firstExecuteFlag.compareAndSet(true, false)) {
                Map<Long, AiKnowledgeDocument> documentMap = knowledgeDocumentService.getKnowledgeDocumentMap(
                        convertSet(knowledgeSegments, AiKnowledgeSegmentSearchRespVO::getDocumentId));
                cacheSegments.set(BeanUtils.toBean(knowledgeSegments, AiChatMessageRespVO.KnowledgeSegment.class,
                        segment -> {
                            AiKnowledgeDocument document = documentMap.get(segment.getDocumentId());
                            segment.setDocumentName(document != null ? document.getName() : null);
                        }));
                if (webSearchResponse != null) {
                    cacheWebSearchPages.set(webSearchResponse.getLists());
                }
            }
            if (StrUtil.isNotEmpty(chunk)) {
                contentBuffer.append(chunk);
            }
            return success(new AiChatMessageSendRespVO()
                    .setSend(BeanUtils.toBean(userMessage, AiChatMessageSendRespVO.Message.class))
                    .setReceive(BeanUtils.toBean(assistantMessage, AiChatMessageSendRespVO.Message.class)
                            .setContent(StrUtil.nullToDefault(chunk, ""))
                            .setReasoningContent("")
                            .setSegments(cacheSegments.get())
                            .setWebSearchPages(cacheWebSearchPages.get())));
        }).doOnComplete(() -> {
            chatMessageMapper.updateById(
                    new AiChatMessage().setId(assistantMessage.getId()).setContent(contentBuffer.toString()));
            assistantMessage.setContent(contentBuffer.toString());
            appendToShortTermHistory(conversation.getId(), userMessage, maxContexts);
            appendToShortTermHistory(conversation.getId(), assistantMessage, maxContexts);
            vectorMemoryService.asyncVectorizeChatPair(userMessage, assistantMessage);
        }).doOnError(throwable -> {
            log.error("[sendAutonomousPlanMessageStream][userId({}) sendReqVO({}) 发生异常]", userId, sendReqVO, throwable);
            if (StrUtil.isNotEmpty(contentBuffer)) {
                chatMessageMapper.updateById(
                        new AiChatMessage().setId(assistantMessage.getId()).setContent(contentBuffer.toString()));
            } else {
                chatMessageMapper.deleteById(assistantMessage.getId());
            }
        }).onErrorResume(error -> Flux.just(error(ErrorCodeConstants.CHAT_STREAM_ERROR)));

        // 挂载 15s 心跳保活脉冲，防止长耗时自主规划与多步工具执行时 Nginx / 网关代理闲置超时掐断长连接
/*        return com.szb.agent.admin.util.ReactiveStreamUtils.attachKeepAlivePing(
                responseStream,
                java.time.Duration.ofSeconds(15),
                () -> success(new AiChatMessageSendRespVO()
                        .setSend(BeanUtils.toBean(userMessage, AiChatMessageSendRespVO.Message.class))
                        .setReceive(BeanUtils.toBean(assistantMessage, AiChatMessageSendRespVO.Message.class)
                                .setContent("")
                                .setReasoningContent("")))
        );*/
    }

    /**
     * 独立驱动有环工作流执行（流式返回节点轨迹与输出结果）
     */
    private Flux<CommonResult<AiChatMessageSendRespVO>> sendWorkflowMessageStream(
            AiChatConversation conversation,
            AiChatMessage userMessage,
            AiChatMessage assistantMessage,
            int maxContexts,
            AiChatMessageSendReqVO sendReqVO,
            Long userId) {

        AiGraphTemplate template = graphTemplateMapper.selectById(sendReqVO.getGraphId());
        String templateName = template != null ? template.getName() : "工作流 #" + sendReqVO.getGraphId();

        StringBuffer contentBuffer = new StringBuffer();

        return Flux.<String>create(sink -> {
            try {
                sink.next("🚀 **已启动工作流执行**：【" + templateName + "】\n\n");
                sink.next("⚙️ 正在驱动有向图节点状态机调度...\n\n");

                Map<String, Object> inputs = new HashMap<>();
                inputs.put("query", sendReqVO.getContent());
                inputs.put("conversationId", conversation.getId());
                inputs.put("userId", userId);

                AiGraphExecutionTriggerReqVO triggerReqVO = AiGraphExecutionTriggerReqVO.builder()
                        .graphId(sendReqVO.getGraphId())
                        .inputs(inputs)
                        .autoRun(true)
                        .build();

                Long executionId = graphService.triggerExecution(triggerReqVO, userId);
                AiGraphExecution execution = graphService.getExecution(executionId);
                List<AiGraphCheckpoint> checkpoints = graphService.getCheckpointList(executionId);

                if (CollUtil.isNotEmpty(checkpoints)) {
                    sink.next("📍 **流程流转轨迹**：\n");
                    for (AiGraphCheckpoint cp : checkpoints) {
                        sink.next(String.format("- 节点 `[%s]` 执行完成（检查点 #%d）\n", cp.getNodeCode(), cp.getId()));
                    }
                    sink.next("\n---\n\n");
                }

                if (execution != null && execution.getStatus() == 2) {
                    sink.next("🎯 **执行结果输出**：\n\n");
                    sink.next(extractOutputFromStateData(execution.getStateData()));
                } else if (execution != null && execution.getStatus() == 1) {
                    sink.next(String.format("⏸️ **流程已挂起等待**：当前已推进至人工审批节点 `[%s]`，等待管理员或审批人核准后恢复执行（执行编码: `%s`）。\n",
                            execution.getCurrentNodeCode(), execution.getCode()));
                } else {
                    sink.next("⚠️ **工作流执行异常中断**，请前往工作流监控中心排查详情。\n");
                }
                sink.complete();
            } catch (Exception e) {
                log.error("[sendWorkflowMessageStream] 执行工作流异常", e);
                sink.next("\n\n❌ 执行工作流异常：" + e.getMessage());
                sink.complete();
            }
        }).map(chunk -> {
            if (StrUtil.isNotEmpty(chunk)) {
                contentBuffer.append(chunk);
            }
            return success(new AiChatMessageSendRespVO()
                    .setSend(BeanUtils.toBean(userMessage, AiChatMessageSendRespVO.Message.class))
                    .setReceive(BeanUtils.toBean(assistantMessage, AiChatMessageSendRespVO.Message.class)
                            .setContent(chunk)
                            .setReasoningContent("")));
        }).doOnComplete(() -> {
            String fullContent = contentBuffer.toString();
            chatMessageMapper.updateById(new AiChatMessage().setId(assistantMessage.getId()).setContent(fullContent));
            assistantMessage.setContent(fullContent);
            appendToShortTermHistory(conversation.getId(), userMessage, maxContexts);
            appendToShortTermHistory(conversation.getId(), assistantMessage, maxContexts);
            vectorMemoryService.asyncVectorizeChatPair(userMessage, assistantMessage);
        }).doOnError(throwable -> {
            log.error("[sendWorkflowMessageStream] 发生错误", throwable);
            if (StrUtil.isNotEmpty(contentBuffer)) {
                chatMessageMapper.updateById(new AiChatMessage().setId(assistantMessage.getId()).setContent(contentBuffer.toString()));
            }
        });
    }

    /**
     * 独立驱动有环工作流执行（同步阻塞模式）
     */
    private AiChatMessageSendRespVO sendWorkflowMessageSync(
            AiChatConversation conversation,
            AiChatMessage userMessage,
            AiChatMessage assistantMessage,
            int maxContexts,
            AiChatMessageSendReqVO sendReqVO,
            Long userId) {

        AiGraphTemplate template = graphTemplateMapper.selectById(sendReqVO.getGraphId());
        String templateName = template != null ? template.getName() : "工作流 #" + sendReqVO.getGraphId();

        StringBuilder sb = new StringBuilder();
        sb.append("🚀 **已启动工作流执行**：【").append(templateName).append("】\n\n");

        Map<String, Object> inputs = new HashMap<>();
        inputs.put("query", sendReqVO.getContent());
        inputs.put("conversationId", conversation.getId());
        inputs.put("userId", userId);

        AiGraphExecutionTriggerReqVO triggerReqVO = AiGraphExecutionTriggerReqVO.builder()
                .graphId(sendReqVO.getGraphId())
                .inputs(inputs)
                .autoRun(true)
                .build();

        Long executionId = graphService.triggerExecution(triggerReqVO, userId);
        AiGraphExecution execution = graphService.getExecution(executionId);
        List<AiGraphCheckpoint> checkpoints = graphService.getCheckpointList(executionId);

        if (CollUtil.isNotEmpty(checkpoints)) {
            sb.append("📍 **流程流转轨迹**：\n");
            for (AiGraphCheckpoint cp : checkpoints) {
                sb.append(String.format("- 节点 `[%s]` 执行完成（检查点 #%d）\n", cp.getNodeCode(), cp.getId()));
            }
            sb.append("\n---\n\n");
        }

        if (execution != null && execution.getStatus() == 2) {
            sb.append("🎯 **执行结果输出**：\n\n");
            sb.append(extractOutputFromStateData(execution.getStateData()));
        } else if (execution != null && execution.getStatus() == 1) {
            sb.append(String.format("⏸️ **流程已挂起等待**：当前已推进至人工审批节点 `[%s]`，等待管理员或审批人核准后恢复执行（执行编码: `%s`）。\n",
                    execution.getCurrentNodeCode(), execution.getCode()));
        } else {
            sb.append("⚠️ **工作流执行异常中断**，请前往工作流监控中心排查详情。\n");
        }

        String finalContent = sb.toString();
        chatMessageMapper.updateById(new AiChatMessage().setId(assistantMessage.getId()).setContent(finalContent));
        assistantMessage.setContent(finalContent);
        appendToShortTermHistory(conversation.getId(), userMessage, maxContexts);
        appendToShortTermHistory(conversation.getId(), assistantMessage, maxContexts);
        vectorMemoryService.asyncVectorizeChatPair(userMessage, assistantMessage);

        return new AiChatMessageSendRespVO()
                .setSend(BeanUtils.toBean(userMessage, AiChatMessageSendRespVO.Message.class))
                .setReceive(BeanUtils.toBean(assistantMessage, AiChatMessageSendRespVO.Message.class).setContent(finalContent));
    }

    /**
     * 将指定工作流模版动态封装为大模型 ReAct / Planning 工具回调
     */
    private ToolCallback buildWorkflowToolCallback(Long graphId, Long userId) {
        AiGraphTemplate template = graphTemplateMapper.selectById(graphId);
        if (template == null) {
            return null;
        }

        String cleanCode = StrUtil.isNotBlank(template.getCode()) ? template.getCode().toLowerCase() : ("workflow_" + graphId);
        cleanCode = cleanCode.replaceAll("[^a-zA-Z0-9_]", "_");
        String toolName = "call_" + cleanCode;
        String toolDesc = String.format("【特定工作流工具: %s】描述：%s。当目标任务需要严格经过多阶段图流程或复杂审批时调用此工具。",
                template.getName(), StrUtil.blankToDefault(template.getDescription(), "特定业务工作流"));

        String schema = """
                {
                  "type": "object",
                  "properties": {
                    "query": { "type": "string", "description": "传递给该工作流初始节点的任务目标或参数描述" }
                  },
                  "required": ["query"]
                }
                """;

        return new ToolCallback() {
            @NotNull
            @Override
            public ToolDefinition getToolDefinition() {
                return ToolDefinition.builder()
                        .name(toolName)
                        .description(toolDesc)
                        .inputSchema(schema)
                        .build();
            }

            @NotNull
            @Override
            public String call(@NotNull String toolInput) {
                log.info("[buildWorkflowToolCallback] Planning 模式调用工作流: graphId={}, input={}", graphId, toolInput);
                try {
                    Map<String, Object> inputs = new HashMap<>();
                    if (StrUtil.isNotBlank(toolInput)) {
                        inputs = objectMapper.readValue(toolInput, new TypeReference<>() {
                        });
                    }
                    AiGraphExecutionTriggerReqVO triggerReqVO = AiGraphExecutionTriggerReqVO.builder()
                            .graphId(graphId)
                            .inputs(inputs)
                            .autoRun(true)
                            .build();

                    Long executionId = graphService.triggerExecution(triggerReqVO, userId);
                    AiGraphExecution execution = graphService.getExecution(executionId);

                    if (execution != null && execution.getStatus() == 1) {
                        return String.format("工作流【%s】已启动并执行至人工审批节点[%s]，当前挂起等待审批 (实例ID: %d)。",
                                template.getName(), execution.getCurrentNodeCode(), executionId);
                    } else if (execution != null && execution.getStatus() == 2) {
                        return String.format("工作流【%s】执行成功！输出数据为: %s",
                                template.getName(), extractOutputFromStateData(execution.getStateData()));
                    } else {
                        return String.format("工作流【%s】执行异常中断 (实例ID: %d)。", template.getName(), executionId);
                    }
                } catch (Exception e) {
                    return "执行工作流失败: " + e.getMessage();
                }
            }
        };
    }

    /**
     * 从工作区 stateData JSON 中解析出最终展示内容
     */
    private String extractOutputFromStateData(String stateDataJson) {
        if (StrUtil.isBlank(stateDataJson)) {
            return "工作流已执行完毕（无数据输出）。";
        }
        try {
            Map<String, Object> stateMap = objectMapper.readValue(stateDataJson, new TypeReference<>() {
            });
            if (stateMap.containsKey("output")) {
                return String.valueOf(stateMap.get("output"));
            } else if (stateMap.containsKey("result")) {
                return String.valueOf(stateMap.get("result"));
            } else if (stateMap.containsKey("finalAnswer")) {
                return String.valueOf(stateMap.get("finalAnswer"));
            } else {
                return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(stateMap);
            }
        } catch (Exception e) {
            return stateDataJson;
        }
    }

}
