package com.szb.agent.admin.controller.admin;

import com.szb.agent.admin.common.pojo.CommonResult;
import com.szb.agent.admin.common.pojo.PageResult;
import com.szb.agent.admin.common.util.object.BeanUtils;
import com.szb.agent.admin.controller.admin.vo.AiChatMessagePageReqVO;
import com.szb.agent.admin.controller.admin.vo.AiChatMessageRespVO;
import com.szb.agent.admin.controller.admin.vo.AiChatMessageSendReqVO;
import com.szb.agent.admin.controller.admin.vo.AiChatMessageSendRespVO;
import com.szb.agent.admin.domain.AiChatMessage;
import com.szb.agent.admin.service.AiChatMessageService;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

/**
 * 管理端：消息记录控制器 (仅管理员可见)
 */
@RestController
@RequestMapping("/admin/chat/message")
public class AdminMessageController {

    @Resource
    private AiChatMessageService chatMessageService;

    /**
     * 分页查询指定会话的历史聊天消息记录
     * @param conversationId 会话 ID
     * @param pageNo 页码，默认第 1 页
     * @param pageSize 每页记录数，默认最大 1000 条
     * @return 分页消息数据结果
     */
    @GetMapping("/page")
    public Mono<CommonResult<PageResult<AiChatMessageRespVO>>> getChatMessagePage(
            @RequestParam("conversationId") Long conversationId,
            @RequestParam(value = "pageNo", defaultValue = "1") Integer pageNo,
            @RequestParam(value = "pageSize", defaultValue = "1000") Integer pageSize) {
        
        AiChatMessagePageReqVO pageReqVO = new AiChatMessagePageReqVO();
        pageReqVO.setConversationId(conversationId);
        pageReqVO.setPageNo(pageNo);
        pageReqVO.setPageSize(pageSize);
        
        PageResult<AiChatMessage> pageResult = chatMessageService.getChatMessagePage(pageReqVO);
        return Mono.just(CommonResult.success(new PageResult<>(
                BeanUtils.toBean(pageResult.getList(), AiChatMessageRespVO.class),
                pageResult.getTotal()
        )));
    }

    /**
     * 管理端触发单 Agent Planning + ReAct 自主任务执行 SSE 流式接口
     */
    @PostMapping(value = "/send-plan-stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<CommonResult<AiChatMessageSendRespVO>> sendPlanMessageStream(
            @Valid @RequestBody AiChatMessageSendReqVO sendReqVO) {
        sendReqVO.setUsePlan(true);
        return Flux.defer(() -> chatMessageService.sendChatMessageStream(sendReqVO, 1L))
                .subscribeOn(Schedulers.boundedElastic());
    }
}
