package com.szb.agent.admin.controller.admin;

import com.szb.agent.admin.common.pojo.CommonResult;
import com.szb.agent.admin.common.pojo.PageResult;
import com.szb.agent.admin.controller.admin.vo.AiChatRolePageReqVO;
import com.szb.agent.admin.controller.admin.vo.AiChatRoleSaveReqVO;
import com.szb.agent.admin.domain.AiChatRole;
import com.szb.agent.admin.service.AiChatRoleService;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

/**
 * 管理后台 - AI 聊天角色管理
 */
@RestController
@RequestMapping("/admin/chat/role")
public class AdminChatRoleController {

    @Resource
    private AiChatRoleService chatRoleService;

    /**
     * 创建 AI 聊天角色
     * @param createReqVO 创建参数
     * @return 新创建的角色的 ID
     */
    @PostMapping("/create")
    public Mono<CommonResult<Long>> createChatRole(@Valid @RequestBody AiChatRoleSaveReqVO createReqVO) {
        return Mono.just(CommonResult.success(chatRoleService.createChatRole(createReqVO)));
    }

    /**
     * 更新 AI 聊天角色信息
     * @param updateReqVO 更新参数
     * @return 更新成功标识
     */
    @PutMapping("/update")
    public Mono<CommonResult<Boolean>> updateChatRole(@Valid @RequestBody AiChatRoleSaveReqVO updateReqVO) {
        chatRoleService.updateChatRole(updateReqVO);
        return Mono.just(CommonResult.success(true));
    }

    /**
     * 删除指定的 AI 聊天角色
     * @param id 角色 ID
     * @return 删除成功标识
     */
    @DeleteMapping("/delete")
    public Mono<CommonResult<Boolean>> deleteChatRole(@RequestParam("id") Long id) {
        chatRoleService.deleteChatRole(id);
        return Mono.just(CommonResult.success(true));
    }

    /**
     * 获取指定的 AI 聊天角色详情
     * @param id 角色 ID
     * @return 角色详情信息
     */
    @GetMapping("/get")
    public Mono<CommonResult<AiChatRole>> getChatRole(@RequestParam("id") Long id) {
        return Mono.just(CommonResult.success(chatRoleService.getChatRole(id)));
    }

    /**
     * 分页查询 AI 聊天角色列表
     * @param pageReqVO 分页查询过滤参数
     * @return 分页列表数据
     */
    @GetMapping("/page")
    public Mono<CommonResult<PageResult<AiChatRole>>> getChatRolePage(@Valid AiChatRolePageReqVO pageReqVO) {
        return Mono.just(CommonResult.success(chatRoleService.getChatRolePage(pageReqVO)));
    }
}
