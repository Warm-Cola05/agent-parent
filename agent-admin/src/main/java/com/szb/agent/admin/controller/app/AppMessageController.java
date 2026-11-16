package com.szb.agent.admin.controller.app;

import com.szb.agent.admin.common.pojo.CommonResult;
import com.szb.agent.admin.common.pojo.PageResult;
import com.szb.agent.admin.common.util.SecurityFrameworkUtils;
import com.szb.agent.admin.common.util.object.BeanUtils;
import com.szb.agent.admin.common.util.collection.CollectionUtils;
import com.szb.agent.admin.controller.app.vo.*;
import com.szb.agent.admin.controller.admin.vo.AiChatMessagePageReqVO;
import com.szb.agent.admin.controller.admin.vo.AiChatMessageSendReqVO;
import com.szb.agent.admin.controller.admin.vo.AiChatMessageSendRespVO;
import com.szb.agent.admin.domain.AiChatMessage;
import com.szb.agent.admin.domain.AiKnowledgeSegment;
import com.szb.agent.admin.domain.AiKnowledgeDocument;
import com.szb.agent.admin.service.AiChatMessageService;
import com.szb.agent.admin.service.AiKnowledgeSegmentService;
import com.szb.agent.admin.service.AiKnowledgeDocumentService;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * AI 聊天消息管理接口 (面向终端用户)
 */
@RestController
@RequestMapping("/chat/message")
public class AppMessageController {

    @Resource
    private AiChatMessageService chatMessageService;

    @Resource
    private AiKnowledgeSegmentService knowledgeSegmentService;

    @Resource
    private AiKnowledgeDocumentService knowledgeDocumentService;

    /**
     * 分页查询指定会话的历史聊天消息记录
     */
    @GetMapping("/page")
    public Mono<CommonResult<PageResult<ChatMessageRespVO>>> getMessagePage(
            @RequestParam("conversationId") Long conversationId,
            @RequestParam(value = "pageNo", defaultValue = "1") Integer pageNo,
            @RequestParam(value = "pageSize", defaultValue = "1000") Integer pageSize) {
        
        return Mono.fromCallable(() -> {
            AiChatMessagePageReqVO pageReqVO = new AiChatMessagePageReqVO();
            pageReqVO.setConversationId(conversationId);
            pageReqVO.setPageNo(pageNo);
            pageReqVO.setPageSize(pageSize);
            
            PageResult<AiChatMessage> pageResult = chatMessageService.getChatMessagePage(pageReqVO);
            List<ChatMessageRespVO> list = BeanUtils.toBean(pageResult.getList(), ChatMessageRespVO.class);
            
            if (list != null && !list.isEmpty()) {
                // Collect all segment IDs across all messages
                java.util.Set<Long> segmentIds = list.stream()
                        .map(ChatMessageRespVO::getSegmentIds)
                        .filter(java.util.Objects::nonNull)
                        .flatMap(java.util.Collection::stream)
                        .collect(Collectors.toSet());
                
                if (!segmentIds.isEmpty()) {
                    // Fetch segments
                    List<AiKnowledgeSegment> segmentsList = knowledgeSegmentService.getKnowledgeSegmentList(segmentIds);
                    Map<Long, AiKnowledgeSegment> segmentsMap = CollectionUtils.convertMap(segmentsList, AiKnowledgeSegment::getId);
                    
                    // Fetch documents for the segments
                    java.util.Set<Long> docIds = segmentsList.stream()
                            .map(AiKnowledgeSegment::getDocumentId)
                            .filter(java.util.Objects::nonNull)
                            .collect(Collectors.toSet());
                    
                    Map<Long, AiKnowledgeDocument> docMap = new HashMap<>();
                    if (!docIds.isEmpty()) {
                        List<AiKnowledgeDocument> docList = knowledgeDocumentService.getKnowledgeDocumentList(docIds);
                        docMap = CollectionUtils.convertMap(docList, AiKnowledgeDocument::getId);
                    }
                    
                    final Map<Long, AiKnowledgeDocument> finalDocMap = docMap;
                    
                    // Populate segments inside each VO message
                    list.forEach(msg -> {
                        if (msg.getSegmentIds() != null && !msg.getSegmentIds().isEmpty()) {
                            List<ChatMessageRespVO.KnowledgeSegment> resolvedSegments = new ArrayList<>();
                            for (Long segId : msg.getSegmentIds()) {
                                AiKnowledgeSegment seg = segmentsMap.get(segId);
                                if (seg != null) {
                                    ChatMessageRespVO.KnowledgeSegment targetSeg = new ChatMessageRespVO.KnowledgeSegment();
                                    targetSeg.setId(seg.getId());
                                    targetSeg.setContent(seg.getContent());
                                    targetSeg.setDocumentId(seg.getDocumentId());
                                    
                                    if (seg.getDocumentId() != null) {
                                        AiKnowledgeDocument doc = finalDocMap.get(seg.getDocumentId());
                                        if (doc != null) {
                                            targetSeg.setDocumentName(doc.getName());
                                        }
                                    }
                                    resolvedSegments.add(targetSeg);
                                }
                            }
                            msg.setSegments(resolvedSegments);
                        }
                    });
                }
            }
            return CommonResult.success(new PageResult<>(list, pageResult.getTotal()));
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 发送聊天消息并返回 SSE 流式响应（支持 usePlan=true 开启 Planning + ReAct 自主执行）
     */
    @PostMapping(value = "/send-stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<CommonResult<ChatMessageSendRespVO>> sendChatMessageStream(
            @Valid @RequestBody ChatMessageSendReqVO sendReqVO) {
        
        return SecurityFrameworkUtils.getLoginUser()
                .flatMapMany(userId -> {
                    AiChatMessageSendReqVO serviceReqVO = BeanUtils.toBean(sendReqVO, AiChatMessageSendReqVO.class);
                    return Flux.defer(() -> chatMessageService.sendChatMessageStream(serviceReqVO, userId))
                            .subscribeOn(Schedulers.boundedElastic())
                            .map(res -> {
                                if (res.getCode() != 0 || res.getData() == null) {
                                    return CommonResult.<ChatMessageSendRespVO>error(res.getCode(), res.getMsg());
                                }
                                return CommonResult.success(convertToSendRespVO(res.getData()));
                            });
                })
                .switchIfEmpty(Flux.just(CommonResult.<ChatMessageSendRespVO>error(401, "请先登录")));
    }

    /**
     * 显式触发单 Agent Planning + ReAct 自主任务执行 SSE 流式响应
     */
    @PostMapping(value = "/send-plan-stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<CommonResult<ChatMessageSendRespVO>> sendPlanMessageStream(
            @Valid @RequestBody ChatMessageSendReqVO sendReqVO) {
        sendReqVO.setUsePlan(true);
        return sendChatMessageStream(sendReqVO);
    }

    private ChatMessageSendRespVO convertToSendRespVO(AiChatMessageSendRespVO source) {
        if (source == null) {
            return null;
        }
        ChatMessageSendRespVO target = new ChatMessageSendRespVO();
        target.setSend(convertToMessage(source.getSend()));
        target.setReceive(convertToMessage(source.getReceive()));
        return target;
    }

    private ChatMessageSendRespVO.Message convertToMessage(AiChatMessageSendRespVO.Message sourceMsg) {
        if (sourceMsg == null) {
            return null;
        }
        ChatMessageSendRespVO.Message targetMsg = new ChatMessageSendRespVO.Message();
        targetMsg.setId(sourceMsg.getId());
        targetMsg.setType(sourceMsg.getType());
        targetMsg.setContent(sourceMsg.getContent());
        targetMsg.setReasoningContent(sourceMsg.getReasoningContent());
        targetMsg.setSegmentIds(sourceMsg.getSegmentIds());
        targetMsg.setCreateTime(sourceMsg.getCreateTime());

        // Map segments
        if (sourceMsg.getSegments() != null) {
            targetMsg.setSegments(CollectionUtils.convertList(sourceMsg.getSegments(), seg -> {
                ChatMessageRespVO.KnowledgeSegment targetSeg = new ChatMessageRespVO.KnowledgeSegment();
                targetSeg.setId(seg.getId());
                targetSeg.setContent(seg.getContent());
                targetSeg.setDocumentId(seg.getDocumentId());
                targetSeg.setDocumentName(seg.getDocumentName());
                return targetSeg;
            }));
        }

        // Map web search pages
        if (sourceMsg.getWebSearchPages() != null) {
            targetMsg.setWebSearchPages(CollectionUtils.convertList(sourceMsg.getWebSearchPages(), wp -> {
                ChatMessageRespVO.WebPage targetWp = new ChatMessageRespVO.WebPage();
                targetWp.setName(wp.getName());
                targetWp.setUrl(wp.getUrl());
                targetWp.setSnippet(wp.getSnippet());
                return targetWp;
            }));
        }
        return targetMsg;
    }
}
