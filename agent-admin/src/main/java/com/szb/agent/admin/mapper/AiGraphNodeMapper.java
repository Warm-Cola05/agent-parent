package com.szb.agent.admin.mapper;

import com.szb.agent.admin.common.mybatis.BaseMapperX;
import com.szb.agent.admin.common.mybatis.LambdaQueryWrapperX;
import com.szb.agent.admin.domain.AiGraphNode;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * 工作流节点配置 Mapper
 */
@Mapper
public interface AiGraphNodeMapper extends BaseMapperX<AiGraphNode> {

    default List<AiGraphNode> selectListByGraphId(Long graphId) {
        return selectList(AiGraphNode::getGraphId, graphId);
    }

    default void deleteByGraphId(Long graphId) {
        delete(new LambdaQueryWrapperX<AiGraphNode>().eq(AiGraphNode::getGraphId, graphId));
    }
}
