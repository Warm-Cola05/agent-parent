package com.szb.agent.admin.service;

import com.szb.agent.admin.common.pojo.PageResult;
import com.szb.agent.admin.domain.AdminUser;
import com.szb.agent.admin.controller.admin.vo.UserPageReqVO;
import com.szb.agent.admin.controller.admin.vo.UserSaveReqVO;

/**
 * 后台用户 Service 接口
 */
public interface AdminUserService {

    /**
     * 创建用户
     *
     * @param createReqVO 创建信息
     * @return 编号
     */
    Long createUser(UserSaveReqVO createReqVO);

    /**
     * 更新用户
     *
     * @param updateReqVO 更新信息
     */
    void updateUser(UserSaveReqVO updateReqVO);

    /**
     * 删除用户
     *
     * @param id 用户编号
     */
    void deleteUser(Long id);

    /**
     * 获得用户
     *
     * @param id 用户编号
     * @return 用户信息
     */
    AdminUser getUser(Long id);

    /**
     * 获得用户分页
     *
     * @param pageReqVO 分页查询条件
     * @return 用户分页结果
     */
    PageResult<AdminUser> getUserPage(UserPageReqVO pageReqVO);

    /**
     * 用户登录
     *
     * @param username 用户名
     * @param password 密码
     * @return 登录用户对象
     */
    AdminUser login(String username, String password);
}
