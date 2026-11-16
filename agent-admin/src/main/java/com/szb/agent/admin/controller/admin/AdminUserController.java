package com.szb.agent.admin.controller.admin;
import com.szb.agent.admin.common.pojo.CommonResult;
import com.szb.agent.admin.common.pojo.PageResult;
import com.szb.agent.admin.domain.AdminUser;
import com.szb.agent.admin.service.AdminUserService;
import com.szb.agent.admin.controller.admin.vo.UserPageReqVO;
import com.szb.agent.admin.controller.admin.vo.UserSaveReqVO;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

/**
 * 管理后台 - 用户管理
 */
@RestController
@RequestMapping("/admin/system/user")
public class AdminUserController {

    @Resource
    private AdminUserService adminUserService;

    /**
     * 创建系统后台用户
     * @param createReqVO 保存参数
     * @return 新创建的用户 ID
     */
    @PostMapping("/create")
    public Mono<CommonResult<Long>> createUser(@Valid @RequestBody UserSaveReqVO createReqVO) {
        return Mono.just(CommonResult.success(adminUserService.createUser(createReqVO)));
    }

    /**
     * 更新系统后台用户信息
     * @param updateReqVO 更新参数
     * @return 更新成功标识
     */
    @PutMapping("/update")
    public Mono<CommonResult<Boolean>> updateUser(@Valid @RequestBody UserSaveReqVO updateReqVO) {
        adminUserService.updateUser(updateReqVO);
        return Mono.just(CommonResult.success(true));
    }

    /**
     * 删除指定的系统后台用户
     * @param id 用户 ID
     * @return 删除成功标识
     */
    @DeleteMapping("/delete")
    public Mono<CommonResult<Boolean>> deleteUser(@RequestParam("id") Long id) {
        adminUserService.deleteUser(id);
        return Mono.just(CommonResult.success(true));
    }

    /**
     * 获取指定的系统后台用户详情
     * @param id 用户 ID
     * @return 用户详情信息
     */
    @GetMapping("/get")
    public Mono<CommonResult<AdminUser>> getUser(@RequestParam("id") Long id) {
        return Mono.just(CommonResult.success(adminUserService.getUser(id)));
    }

    /**
     * 分页查询系统后台用户列表
     * @param pageReqVO 分页过滤参数
     * @return 用户分页列表数据
     */
    @GetMapping("/page")
    public Mono<CommonResult<PageResult<AdminUser>>> getUserPage(@Valid UserPageReqVO pageReqVO) {
        return Mono.just(CommonResult.success(adminUserService.getUserPage(pageReqVO)));
    }
}
