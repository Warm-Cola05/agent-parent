package com.szb.agent.admin.mapper;

import com.szb.agent.admin.common.mybatis.BaseMapperX;
import com.szb.agent.admin.common.mybatis.LambdaQueryWrapperX;
import com.szb.agent.admin.common.pojo.PageResult;
import com.szb.agent.admin.domain.AdminUser;
import com.szb.agent.admin.controller.admin.vo.UserPageReqVO;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface AdminUserMapper extends BaseMapperX<AdminUser> {

    default PageResult<AdminUser> selectPage(UserPageReqVO pageReqVO) {
        return selectPage(pageReqVO, new LambdaQueryWrapperX<AdminUser>()
                .likeIfPresent(AdminUser::getUsername, pageReqVO.getUsername())
                .eqIfPresent(AdminUser::getMobile, pageReqVO.getMobile())
                .eqIfPresent(AdminUser::getNickname, pageReqVO.getNickname()));
    }


}
