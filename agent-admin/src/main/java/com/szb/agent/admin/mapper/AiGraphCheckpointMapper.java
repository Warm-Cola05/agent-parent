package com.szb.agent.admin.mapper;

import com.szb.agent.admin.common.mybatis.BaseMapperX;
import com.szb.agent.admin.common.mybatis.LambdaQueryWrapperX;
import com.szb.agent.admin.domain.AiGraphCheckpoint;
import org.apache.ibatis.annotations.Mapper;
import java.util.List;

/**
 * 工作流状态历史检查点 Mapper
 */
@Mapper
public interface AiGraphCheckpointMapper extends BaseMapperX<AiGraphCheckpoint> {

    default List<AiGraphCheckpoint> selectListByExecutionId(Long executionId) {
        return selectList(new LambdaQueryWrapperX<AiGraphCheckpoint>()
                .eq(AiGraphCheckpoint::getExecutionId, executionId)
                .orderByAsc(AiGraphCheckpoint::getId));
    }
}
