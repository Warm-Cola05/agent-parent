package com.szb.agent.admin.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.*;
import java.time.LocalDateTime;

/**
 * 工作流状态历史检查点 (用于有环流的状态追溯与时间旅行)
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@TableName("ai_graph_checkpoint")
public class AiGraphCheckpoint {

    /**
     * 检查点 ID
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 运行实例 ID
     */
    private Long executionId;

    /**
     * 生成检查点时的节点 Code
     */
    private String nodeCode;

    /**
     * 该节点执行完毕后的 State 全局数据备份快照 (JSON 格式)
     */
    private String stateSnapshot;

    /**
     * 创建者
     */
    private String creator;

    /**
     * 创建时间 (检查点生成时间)
     */
    private LocalDateTime createTime;
}
