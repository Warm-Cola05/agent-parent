package com.szb.agent.admin.service.impl;

import com.szb.agent.admin.common.pojo.PageResult;
import com.szb.agent.admin.controller.admin.vo.graph.*;
import com.szb.agent.admin.domain.*;
import com.szb.agent.admin.mapper.*;
import com.szb.agent.admin.service.AiGraphService;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 智能体有环工作流 Service 实现类
 */
@Service
public class AiGraphServiceImpl implements AiGraphService {

    @Resource
    private AiGraphTemplateMapper templateMapper;

    @Resource
    private AiGraphNodeMapper nodeMapper;

    @Resource
    private AiGraphEdgeMapper edgeMapper;

    @Resource
    private AiGraphExecutionMapper executionMapper;

    @Resource
    private AiGraphCheckpointMapper checkpointMapper;

    @Resource
    private com.szb.agent.admin.engine.AiGraphEngine graphEngine;

    @Resource
    private com.fasterxml.jackson.databind.ObjectMapper objectMapper;


    @Override
    public Long createGraphTemplate(AiGraphTemplateSaveReqVO createReqVO) {
        //  使用建造者模式构建智能体有环工作流模版实体对象，并将入参VO中的各项属性（编码、名称、描述、状态）赋值到实体中
        AiGraphTemplate template = AiGraphTemplate.builder()
                .code(createReqVO.getCode())
                .name(createReqVO.getName())
                .description(createReqVO.getDescription())
                .status(createReqVO.getStatus())
                .build();
        //  调用 mapper 的 insert 方法，将构建好的有环工作流模版实体数据插入数据库中保存
        templateMapper.insert(template);
        //  返回插入成功后由数据库自动生成或者框架回填的模版主键 ID
        return template.getId();
    }

    @Override
    public void updateGraphTemplate(AiGraphTemplateSaveReqVO updateReqVO) {
        //  根据更新请求VO中传入的模版主键ID，调用 mapper 从数据库中查询对应的有环工作流模版实体
        AiGraphTemplate template = templateMapper.selectById(updateReqVO.getId());
        //  判断查询出来的模版实体是否为空，如果不为空则执行更新逻辑
        if (template != null) {
            //  将更新请求VO中的工作流编码赋值给已查询到的模版实体对象
            template.setCode(updateReqVO.getCode());
            //  将更新请求VO中的工作流名称赋值给已查询到的模版实体对象
            template.setName(updateReqVO.getName());
            //  将更新请求VO中的工作流描述信息赋值给已查询到的模版实体对象
            template.setDescription(updateReqVO.getDescription());
            //  将更新请求VO中的启用状态赋值给已查询到的模版实体对象
            template.setStatus(updateReqVO.getStatus());
            //  调用 mapper 的 updateById 方法，将修改后的模版数据更新回数据库中
            templateMapper.updateById(template);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteGraphTemplate(Long id) {
        //  调用 templateMapper 的 deleteById 方法，根据模版主键ID删除有环工作流模版主表记录
        templateMapper.deleteById(id);
        //  调用 nodeMapper 的 deleteByGraphId 方法，级联删除该模版关联的所有工作流节点记录
        nodeMapper.deleteByGraphId(id);
        //  调用 edgeMapper 的 deleteByGraphId 方法，级联删除该模版关联的所有工作流连线（边）记录
        edgeMapper.deleteByGraphId(id);
    }

    @Override
    public AiGraphTemplate getGraphTemplate(Long id) {
        //  根据传入的模版主键ID，调用 templateMapper 查询数据库中对应的有环工作流模版实体并直接返回
        return templateMapper.selectById(id);
    }

    @Override
    public PageResult<AiGraphTemplate> getGraphTemplatePage(AiGraphTemplatePageReqVO pageReqVO) {
        //  传入包含分页参数和查询条件的请求VO，调用 templateMapper 的 selectPage 方法进行分页查询并直接返回分页结果
        return templateMapper.selectPage(pageReqVO);
    }

    @Override
    public List<AiGraphTemplate> getGraphTemplateList() {
        return templateMapper.selectList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveGraphDetails(AiGraphDetailSaveReqVO saveReqVO) {
        //  从保存请求VO中获取当前需要保存的有环工作流模版主键ID
        Long graphId = saveReqVO.getGraphId();
        
        //  调用 nodeMapper 的 deleteByGraphId 方法，根据当前工作流模版ID清除该模版下已有的所有节点记录，以便重新保存
        nodeMapper.deleteByGraphId(graphId);
        //  调用 edgeMapper 的 deleteByGraphId 方法，根据当前工作流模版ID清除该模版下已有的所有连线记录，以便重新保存
        edgeMapper.deleteByGraphId(graphId);

        //  判断保存请求VO中传入的新节点列表是否不为空，如果不为空则遍历并插入新节点数据
        if (saveReqVO.getNodes() != null) {
            //  遍历请求参数中的每一个节点VO对象，准备将其转换为对应的数据库实体对象
            for (AiGraphNodeVO nodeVO : saveReqVO.getNodes()) {
                //  使用建造者模式构建有环工作流节点实体，将模版ID以及节点VO的编码、名称、类型、角色ID和配置数据等属性赋值过去
                AiGraphNode node = AiGraphNode.builder()
                        .graphId(graphId)
                        .nodeCode(nodeVO.getNodeCode())
                        .name(nodeVO.getName())
                        .type(nodeVO.getType())
                        .roleId(nodeVO.getRoleId())
                        .configData(nodeVO.getConfigData())
                        .build();
                //  调用 nodeMapper 的 insert 方法，将转换并构建好的节点实体数据逐条插入到数据库节点表中
                nodeMapper.insert(node);
            }
        }

        //  判断保存请求VO中传入的新连线（边）列表是否不为空，如果不为空则遍历并插入新连线数据
        if (saveReqVO.getEdges() != null) {
            //  遍历请求参数中的每一个连线VO对象，准备将其转换为对应的数据库实体对象
            for (AiGraphEdgeVO edgeVO : saveReqVO.getEdges()) {
                //  使用建造者模式构建有环工作流连线（边）实体，将模版ID以及连线VO的起点编码、终点编码、流转条件类型和条件表达式等属性赋值过去
                AiGraphEdge edge = AiGraphEdge.builder()
                        .graphId(graphId)
                        .fromNodeCode(edgeVO.getFromNodeCode())
                        .toNodeCode(edgeVO.getToNodeCode())
                        .conditionType(edgeVO.getConditionType())
                        .conditionExpression(edgeVO.getConditionExpression())
                        .build();
                //  调用 edgeMapper 的 insert 方法，将转换并构建好的连线实体数据逐条插入到数据库连线（边）表中
                edgeMapper.insert(edge);
            }
        }
    }

    @Override
    public AiGraphDetailRespVO getGraphDetail(Long graphId) {
        //  根据传入的工作流模版主键ID，调用 templateMapper 从数据库中查询该模版实体数据
        AiGraphTemplate template = templateMapper.selectById(graphId);
        //  判断查询出来的模版实体是否为空，若为空说明模版不存在，则直接返回 null
        if (template == null) {
            //  返回空结果
            return null;
        }

        //  实例化一个用于返回的智能体有环工作流详情响应VO对象
        AiGraphDetailRespVO respVO = new AiGraphDetailRespVO();
        //  将工作流模版的 ID 赋值给响应VO对象
        respVO.setGraphId(template.getId());
        //  将工作流模版的编码赋值给响应VO对象
        respVO.setCode(template.getCode());
        //  将工作流模版的名称赋值给响应VO对象
        respVO.setName(template.getName());
        //  将工作流模版的详细描述赋值给响应VO对象
        respVO.setDescription(template.getDescription());
        //  将工作流模版的启用状态赋值给响应VO对象
        respVO.setStatus(template.getStatus());

        //  调用 nodeMapper 根据工作流模版ID从数据库中查询出属于该模版的所有节点实体列表
        List<AiGraphNode> nodes = nodeMapper.selectListByGraphId(graphId);
        //  将查询出的节点实体列表利用 Java Stream 流式处理，映射并转换为节点VO列表，最后收集为 List 集合
        List<AiGraphNodeVO> nodeVOs = nodes.stream().map(node -> {
            //  实例化一个新的节点VO对象，用于接收并转换节点实体的数据
            AiGraphNodeVO vo = new AiGraphNodeVO();
            //  将节点实体的节点编码赋值给新创建的节点VO对象
            vo.setNodeCode(node.getNodeCode());
            //  将节点实体的节点名称赋值给新创建的节点VO对象
            vo.setName(node.getName());
            //  将节点实体的节点类型赋值给新创建的节点VO对象
            vo.setType(node.getType());
            //  将节点实体关联的角色ID赋值给新创建的节点VO对象
            vo.setRoleId(node.getRoleId());
            //  将节点实体的具体配置数据 JSON 串赋值给新创建的节点VO对象
            vo.setConfigData(node.getConfigData());
            //  返回转换完成的单个节点VO对象
            return vo;
        }).collect(Collectors.toList());
        //  将转换好的节点VO列表设置到返回的详情响应VO对象中
        respVO.setNodes(nodeVOs);

        //  调用 edgeMapper 根据工作流模版ID从数据库中查询出属于该模版的所有连线实体列表
        List<AiGraphEdge> edges = edgeMapper.selectListByGraphId(graphId);
        //  将查询出的连线（边）实体列表利用 Java Stream 流式处理，映射并转换为连线VO列表，最后收集为 List 集合
        List<AiGraphEdgeVO> edgeVOs = edges.stream().map(edge -> {
            //  实例化一个新的连线VO对象，用于接收并转换连线实体的数据
            AiGraphEdgeVO vo = new AiGraphEdgeVO();
            //  将连线实体的起点节点编码赋值给新创建的连线VO对象
            vo.setFromNodeCode(edge.getFromNodeCode());
            //  将连线实体的终点节点编码赋值给新创建的连线VO对象
            vo.setToNodeCode(edge.getToNodeCode());
            //  将连线实体的流转条件类型赋值给新创建的连线VO对象
            vo.setConditionType(edge.getConditionType());
            //  将连线实体的条件表达式赋值给新创建的连线VO对象
            vo.setConditionExpression(edge.getConditionExpression());
            //  返回转换完成的单个连线VO对象
            return vo;
        }).collect(Collectors.toList());
        //  将转换好的连线VO列表设置到返回的详情响应VO对象中
        respVO.setEdges(edgeVOs);

        //  返回填充完模版信息、节点列表以及连线列表的完整详情响应VO对象
        return respVO;
    }

    @Override
    public PageResult<AiGraphExecution> getExecutionPage(AiGraphExecutionPageReqVO pageReqVO) {
        //  传入包含分页参数和查询条件的执行记录请求VO，调用 executionMapper 的 selectPage 方法进行分页查询并直接返回分页结果
        return executionMapper.selectPage(pageReqVO);
    }

    @Override
    public AiGraphExecution getExecution(Long id) {
        //  根据传入的执行记录主键ID，调用 executionMapper 查询数据库中对应的有环工作流执行记录实体并直接返回
        return executionMapper.selectById(id);
    }

    @Override
    public List<AiGraphCheckpoint> getCheckpointList(Long executionId) {
        //  根据传入的工作流执行记录ID，调用 checkpointMapper 从数据库中查询该执行流下产生的所有检查点（Checkpoint）记录列表并直接返回
        return checkpointMapper.selectListByExecutionId(executionId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long triggerExecution(AiGraphExecutionTriggerReqVO triggerReqVO, Long userId) {
        Long graphId = triggerReqVO.getGraphId();
        AiGraphTemplate template = templateMapper.selectById(graphId);
        if (template == null) {
            throw new IllegalArgumentException("工作流模版不存在: " + graphId);
        }

        // 初始化工作区数据 (JSON)
        String initialDataJson = "{}";
        if (triggerReqVO.getInputs() != null) {
            try {
                initialDataJson = objectMapper.writeValueAsString(triggerReqVO.getInputs());
            } catch (Exception e) {
                initialDataJson = "{}";
            }
        }

        // 插入运行实例
        AiGraphExecution execution = AiGraphExecution.builder()
                .code("EXEC_" + cn.hutool.core.util.IdUtil.fastSimpleUUID())
                .graphId(graphId)
                .userId(userId != null ? userId : 1L)
                .status(0) // 0: 运行中
                .currentNodeCode("START")
                .stateData(initialDataJson)
                .build();
        executionMapper.insert(execution);

        // 如果配置了自动运行，则驱动图引擎运行至终态或挂起 (保护限制最大20步)
        if (Boolean.TRUE.equals(triggerReqVO.getAutoRun())) {
            graphEngine.runUntilEndOrPause(execution.getId(), 20);
        }

        return execution.getId();
    }

    @Override
    public AiGraphExecution stepExecution(Long executionId) {
        return graphEngine.executeStep(executionId);
    }
}

