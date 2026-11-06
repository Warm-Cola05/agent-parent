package com.szb.agent.admin.mapper;

import com.szb.agent.admin.common.mybatis.BaseMapperX;
import com.szb.agent.admin.common.mybatis.LambdaQueryWrapperX;
import com.szb.agent.admin.common.pojo.PageResult;
import com.szb.agent.admin.domain.AiModel;
import com.szb.agent.admin.controller.admin.vo.AiModelPageReqVO;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface AiModelMapper extends BaseMapperX<AiModel> {

    default PageResult<AiModel> selectPage(AiModelPageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<AiModel>()
                .likeIfPresent(AiModel::getName, reqVO.getName())
                .eqIfPresent(AiModel::getModel, reqVO.getModel())
                .eqIfPresent(AiModel::getPlatform, reqVO.getPlatform())
                .orderByAsc(AiModel::getSort));
    }

    default List<AiModel> selectListByStatusAndType(Integer status, Integer type, String platform) {
        return selectList(new LambdaQueryWrapperX<AiModel>()
                .eq(AiModel::getStatus, status)
                .eq(AiModel::getType, type)
                .eqIfPresent(AiModel::getPlatform, platform)
                .orderByAsc(AiModel::getSort));
    }
}
