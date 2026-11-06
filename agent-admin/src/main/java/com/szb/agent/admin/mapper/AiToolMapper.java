package com.szb.agent.admin.mapper;

import com.szb.agent.admin.common.mybatis.BaseMapperX;
import com.szb.agent.admin.common.mybatis.LambdaQueryWrapperX;
import com.szb.agent.admin.common.pojo.PageResult;
import com.szb.agent.admin.domain.AiTool;
import com.szb.agent.admin.controller.admin.vo.AiToolPageReqVO;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * AI 工具 Mapper
 */
@Mapper
public interface AiToolMapper extends BaseMapperX<AiTool> {

    default PageResult<AiTool> selectPage(AiToolPageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<AiTool>()
                .likeIfPresent(AiTool::getName, reqVO.getName())
                .eqIfPresent(AiTool::getDescription, reqVO.getDescription())
                .eqIfPresent(AiTool::getStatus, reqVO.getStatus())
                .betweenIfPresent(AiTool::getCreateTime, reqVO.getCreateTime())
                .orderByDesc(AiTool::getId));
    }

    default List<AiTool> selectListByStatus(Integer status) {
        return selectList(new LambdaQueryWrapperX<AiTool>()
                .eq(AiTool::getStatus, status)
                .orderByDesc(AiTool::getId));
    }

}