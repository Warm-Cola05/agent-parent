package com.szb.agent.admin.service.impl;

import com.szb.agent.admin.common.pojo.PageResult;
import com.szb.agent.admin.common.util.object.BeanUtils;
import com.szb.agent.admin.controller.admin.vo.AiToolPageReqVO;
import com.szb.agent.admin.controller.admin.vo.AiToolSaveReqVO;
import com.szb.agent.admin.domain.AiTool;
import com.szb.agent.admin.mapper.AiToolMapper;
import com.szb.agent.admin.service.AiToolService;
import jakarta.annotation.Resource;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.resolution.ToolCallbackResolver;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import java.util.Collection;
import java.util.List;

import static com.szb.agent.admin.common.constants.ErrorCodeConstants.TOOL_NAME_NOT_EXISTS;
import static com.szb.agent.admin.common.constants.ErrorCodeConstants.TOOL_NOT_EXISTS;
import static com.szb.agent.admin.common.exception.util.ServiceExceptionUtil.exception;

/**
 * AI 工具 Service 实现类
 */
@Service
@Validated
public class AiToolServiceImpl implements AiToolService {

    @Resource
    private AiToolMapper toolMapper;

    // Spring AI 工具调用体系里的「工具名称查找器」，根据模型返回的 `toolName`，
    // 运行时找到对应的 `ToolCallback`，交给 ToolCallingManager 去执行工具逻辑**Spring。
    @Resource
    private ToolCallbackResolver toolCallbackResolver;

    @Override
    public Long createTool(AiToolSaveReqVO createReqVO) {
        // 校验名称是否存在
        //  调用 validateToolNameExists 方法校验传入的工具名称是否在系统中存在/合法，若不存在则会抛出异常
        validateToolNameExists(createReqVO.getName());

        // 插入
        //  使用 BeanUtils 工具类将 createReqVO 请求对象转换为 AiTool 实体对象
        AiTool tool = BeanUtils.toBean(createReqVO, AiTool.class);
        //  调用 toolMapper 的 insert 方法将新的工具数据持久化到数据库中
        toolMapper.insert(tool);
        //  返回新插入工具的主键 ID
        return tool.getId();
    }

    @Override
    public void updateTool(AiToolSaveReqVO updateReqVO) {
        // 1.1 校验存在
        //  调用 validateToolExists 方法校验要更新的工具 ID 对应的数据在数据库中是否存在，若不存在则抛出异常
        validateToolExists(updateReqVO.getId());
        // 1.2 校验名称是否存在
        //  调用 validateToolNameExists 方法校验修改后的工具名称是否有效，若无效则抛出异常
        validateToolNameExists(updateReqVO.getName());

        // 2. 更新
        //  使用 BeanUtils 工具类将 updateReqVO 请求对象转换为 AiTool 实体对象
        AiTool updateObj = BeanUtils.toBean(updateReqVO, AiTool.class);
        //  调用 toolMapper 的 updateById 方法根据主键 ID 更新数据库中的工具记录
        toolMapper.updateById(updateObj);
    }

    @Override
    public void deleteTool(Long id) {
        // 校验存在
        //  调用 validateToolExists 方法校验待删除的工具 ID 在数据库中是否存在，若不存在则抛出异常
        validateToolExists(id);
        // 删除
        //  调用 toolMapper 的 deleteById 方法根据主键 ID 从数据库中删除该工具记录
        toolMapper.deleteById(id);
    }

    @Override
    public void validateToolExists(Long id) {
        //  调用 toolMapper 的 selectById 方法根据 ID 查询对应的工具数据，如果返回结果为 null（即不存在该工具）
        if (toolMapper.selectById(id) == null) {
            //  抛出工具不存在的服务异常（TOOL_NOT_EXISTS）
            throw exception(TOOL_NOT_EXISTS);
        }
    }

    private void validateToolNameExists(String name) {
        //  使用 toolCallbackResolver 根据工具名称进行解析，获取对应的 ToolCallback 回调对象
        ToolCallback toolCallback = toolCallbackResolver.resolve(name);
        //  如果解析出来的 toolCallback 对象为 null，说明该工具名称在系统中未被正确注册或不存在
        if (toolCallback == null) {
            //  抛出工具名称不存在的服务异常（TOOL_NAME_NOT_EXISTS），并带上未被解析的工具名称
            throw exception(TOOL_NAME_NOT_EXISTS, name);
        }
    }

    @Override
    public AiTool getTool(Long id) {
        //  调用 toolMapper 的 selectById 方法根据主键 ID 查询对应的工具数据并返回
        return toolMapper.selectById(id);
    }

    @Override
    public List<AiTool> getToolList(Collection<Long> ids) {
        //  调用 toolMapper 的 selectByIds 方法根据给定的 ID 集合批量查询工具记录并返回
        return toolMapper.selectByIds(ids);
    }

    @Override
    public PageResult<AiTool> getToolPage(AiToolPageReqVO pageReqVO) {
        //  调用 toolMapper 的 selectPage 方法根据分页查询请求参数进行分页查询并返回结果
        return toolMapper.selectPage(pageReqVO);
    }

    @Override
    public List<AiTool> getToolListByStatus(Integer status) {
        //  调用 toolMapper 的 selectListByStatus 方法根据指定的工具状态查询对应的工具列表并返回
        return toolMapper.selectListByStatus(status);
    }

}
