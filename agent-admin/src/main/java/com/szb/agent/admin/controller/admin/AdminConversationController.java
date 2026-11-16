package com.szb.agent.admin.controller.admin;

import com.szb.agent.admin.common.pojo.CommonResult;
import com.szb.agent.admin.common.pojo.PageResult;
import com.szb.agent.admin.common.util.object.BeanUtils;
import com.szb.agent.admin.controller.admin.vo.AiChatConversationPageReqVO;
import com.szb.agent.admin.controller.admin.vo.AiChatConversationRespVO;
import com.szb.agent.admin.domain.AiChatConversation;
import com.szb.agent.admin.domain.AiChatRole;
import com.szb.agent.admin.service.AiChatConversationService;
import com.szb.agent.admin.service.AiChatRoleService;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * 管理端：会话管理控制器 (仅管理员可见)
 */
@RestController
@RequestMapping("/admin/chat/conversation")
public class AdminConversationController {

    @Resource
    private AiChatConversationService chatConversationService;

    @Resource
    private AiChatRoleService chatRoleService;

    /**
     * 分页获取所有会话记录
     * @param userId 可选的用户 ID 过滤
     * @param title 可选的会话标题关键词过滤
     * @param pageNo 页码
     * @param pageSize 每页条数
     * @return 分页会话数据结果
     */
    @GetMapping("/page")
    public Mono<CommonResult<PageResult<AiChatConversationRespVO>>> getConversationPage(
            @RequestParam(value = "userId", required = false) Long userId,
            @RequestParam(value = "title", required = false) String title,
            @RequestParam("pageNo") Integer pageNo,
            @RequestParam("pageSize") Integer pageSize) {
        
        AiChatConversationPageReqVO pageReqVO = new AiChatConversationPageReqVO();
        pageReqVO.setUserId(userId);
        pageReqVO.setTitle(title);
        pageReqVO.setPageNo(pageNo);
        pageReqVO.setPageSize(pageSize);
        
        PageResult<AiChatConversation> pageResult = chatConversationService.getChatConversationPage(pageReqVO);
        
        List<AiChatConversationRespVO> list = BeanUtils.toBean(pageResult.getList(), AiChatConversationRespVO.class);
        if (list != null && !list.isEmpty()) {
            java.util.Set<Long> roleIds = list.stream()
                    .map(AiChatConversationRespVO::getRoleId)
                    .filter(java.util.Objects::nonNull)
                    .collect(java.util.stream.Collectors.toSet());
            if (!roleIds.isEmpty()) {
                java.util.Map<Long, AiChatRole> roleMap = chatRoleService.getChatRoleMap(roleIds);
                list.forEach(vo -> {
                    if (vo.getRoleId() != null) {
                        AiChatRole role = roleMap.get(vo.getRoleId());
                        if (role != null) {
                            vo.setRoleName(role.getName());
                        }
                    }
                });
            }
        }
        
        return Mono.just(CommonResult.success(new PageResult<>(list, pageResult.getTotal())));
    }

    /**
     * 获得指定会话详情
     * @param id 会话 ID
     * @return 会话详情响应
     */
    @GetMapping("/get")
    public Mono<CommonResult<AiChatConversationRespVO>> getConversation(@RequestParam("id") Long id) {
        AiChatConversation conversation = chatConversationService.getChatConversation(id);
        if (conversation == null) {
            return Mono.just(CommonResult.success(null));
        }
        AiChatConversationRespVO vo = BeanUtils.toBean(conversation, AiChatConversationRespVO.class);
        if (vo.getRoleId() != null) {
            AiChatRole role = chatRoleService.getChatRole(vo.getRoleId());
            if (role != null) {
                vo.setRoleName(role.getName());
            }
        }
        return Mono.just(CommonResult.success(vo));
    }

    /**
     * 管理员删除指定会话及其关联的所有聊天消息
     * @param id 会话 ID
     * @return 删除成功标识
     */
    @DeleteMapping("/delete")
    public Mono<CommonResult<Boolean>> deleteConversation(@RequestParam("id") Long id) {
        chatConversationService.deleteChatConversationByAdmin(id);
        return Mono.just(CommonResult.success(true));
    }
}
