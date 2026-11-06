package com.szb.agent.admin.mapper;

import com.szb.agent.admin.common.mybatis.BaseMapperX;
import com.szb.agent.admin.common.mybatis.LambdaQueryWrapperX;
import com.szb.agent.admin.domain.AiGraphEdge;
import org.apache.ibatis.annotations.Mapper;
import java.util.List;

/**
 * 工作流连线/路由配置 Mapper
 */
@Mapper
public interface AiGraphEdgeMapper extends BaseMapperX<AiGraphEdge> {

    default List<AiGraphEdge> selectListByGraphId(Long graphId) {
        return selectList(AiGraphEdge::getGraphId, graphId);
    }

    default void deleteByGraphId(Long graphId) {
        delete(new LambdaQueryWrapperX<AiGraphEdge>().eq(AiGraphEdge::getGraphId, graphId));
    }
}
