package com.szb.agent.admin.service.impl;

import com.szb.agent.admin.common.enums.AiPlatformEnum;
import com.szb.agent.admin.common.enums.CommonStatusEnum;
import com.szb.agent.admin.common.pojo.PageResult;
import com.szb.agent.admin.common.util.object.BeanUtils;
import com.szb.agent.admin.controller.admin.vo.AiModelPageReqVO;
import com.szb.agent.admin.controller.admin.vo.AiModelSaveReqVO;
import com.szb.agent.admin.core.AiModelFactory;
import com.szb.agent.admin.domain.AiModel;
import com.szb.agent.admin.mapper.AiModelMapper;
import com.szb.agent.admin.service.AiModelService;
import jakarta.annotation.Resource;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.qdrant.QdrantVectorStore;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import java.util.List;
import java.util.Map;

import static com.szb.agent.admin.common.constants.ErrorCodeConstants.MODEL_DISABLE;
import static com.szb.agent.admin.common.constants.ErrorCodeConstants.MODEL_NOT_EXISTS;
import static com.szb.agent.admin.common.exception.util.ServiceExceptionUtil.exception;

/**
 * AI 模型 Service 实现类
 */
@Service
@Validated
public class AiModelServiceImpl implements AiModelService {

    @Resource
    private AiModelMapper modelMapper;

    @Resource
    private AiModelFactory modelFactory;

    @Override
    public Long createModel(AiModelSaveReqVO createReqVO) {
        // 1校验
        //  调用 AiPlatformEnum 中的 validatePlatform 方法来验证传入的模型平台标识是否合法
        AiPlatformEnum.validatePlatform(createReqVO.getPlatform());

        // 2. 插入
        //  使用 BeanUtils 工具类，将新增请求传输对象 createReqVO 的属性复制映射并生成对应的 AiModel 实体对象
        AiModel model = BeanUtils.toBean(createReqVO, AiModel.class);
        //  调用 modelMapper 数据库持久层接口 of insert 方法，将模型实体对象插入到数据库中
        modelMapper.insert(model);
        //  返回插入数据库后自动生成并赋值在实体对象中的主键 ID
        return model.getId();
    }

    @Override
    public void updateModel(AiModelSaveReqVO updateReqVO) {
        // 1. 校验
        //  调用 validateModelExists 内部校验方法，根据主键 ID 验证要更新的模型记录是否在数据库中存在
        validateModelExists(updateReqVO.getId());
        //  调用 AiPlatformEnum 中的 validatePlatform 方法，验证更新请求中填写的模型平台标识是否合法
        AiPlatformEnum.validatePlatform(updateReqVO.getPlatform());

        // 2. 更新
        //  使用 BeanUtils 工具类，将更新请求传输对象 updateReqVO 的属性映射转换成对应的 AiModel 实体对象
        AiModel updateObj = BeanUtils.toBean(updateReqVO, AiModel.class);
        //  调用 modelMapper 数据库持久层接口的 updateById 方法，根据主键更新对应的模型字段信息
        modelMapper.updateById(updateObj);

        // 3. 挂载热注销钩子：当模型配置更新时，主动清除该模型已缓存的 API 客户端
        modelFactory.evictModelCache(updateReqVO.getId());
    }

    @Override
    public void deleteModel(Long id) {
        // 校验存在
        //  调用 validateModelExists 内部校验方法，根据主键 ID 验证要删除的模型记录是否在数据库中存在
        validateModelExists(id);
        // 删除
        //  调用 modelMapper 数据库持久层接口的 deleteById 方法，根据主键 ID 从数据库中逻辑删除或物理删除该条模型记录
        modelMapper.deleteById(id);

        // 挂载热注销钩子：当模型被删除时，同步清空对应的 API 客户端缓存
        modelFactory.evictModelCache(id);
    }

    private AiModel validateModelExists(Long id) {
        //  调用 modelMapper 数据库持久层接口的 selectById 方法，根据主键 ID 查询对应的模型对象并将其赋给变量 model
        AiModel model = modelMapper.selectById(id);
        //  再次调用 modelMapper.selectById 方法判断返回结果是否为 null，若为 null 则说明记录不存在
        if (model == null) {
            //  若模型记录不存在，则通过 exception 方法创建并抛出标识模型不存在的业务异常
            throw exception(MODEL_NOT_EXISTS);
        }
        //  校验通过，说明记录存在，返回查询到的模型对象 model
        return model;
    }

    @Override
    public AiModel getModel(Long id) {
        //  调用 modelMapper 数据库持久层接口的 selectById 方法，根据主键 ID 获取并直接返回对应的模型对象
        return modelMapper.selectById(id);
    }


    @Override
    public PageResult<AiModel> getModelPage(AiModelPageReqVO pageReqVO) {
        //  调用 modelMapper 数据库持久层接口的 selectPage 方法，根据分页查询条件进行查询并返回分页结果 PageResult
        return modelMapper.selectPage(pageReqVO);
    }

    @Override
    public AiModel validateModel(Long id) {
        //  调用 validateModelExists 方法，校验并获取对应主键 ID 且必须存在于数据库中的模型记录
        AiModel model = validateModelExists(id);
        //  调用 CommonStatusEnum 状态枚举的 isDisable 方法，判断该模型的当前状态是否为禁用状态
        if (CommonStatusEnum.isDisable(model.getStatus())) {
            //  若模型状态为禁用状态，则通过 exception 方法创建并抛出模型已被禁用的业务异常
            throw exception(MODEL_DISABLE);
        }
        //  校验均通过后，将有效的模型对象 model 返回
        return model;
    }

    @Override
    public List<AiModel> getModelListByStatusAndType(Integer status, Integer type, String platform) {
        //  调用 modelMapper 数据库持久层接口的 selectListByStatusAndType 方法，根据状态、类型、平台参数查询对应的模型列表并返回
        return modelMapper.selectListByStatusAndType(status, type, platform);
    }

    // ========== 与 Spring AI 集成 ==========

    @Override
    public ChatModel getChatModel(Long id) {
        //  调用 validateModel 校验方法，验证该 ID 对应的模型存在且处于启用状态，并获取模型对象
        AiModel model = validateModel(id);
        //  调用模型工厂类 modelFactory 的 getOrCreateChatModel 方法，根据模型实体信息获取或创建 ChatModel 并返回
        return modelFactory.getOrCreateChatModel(model);
    }

    @Override
    public VectorStore getOrCreateVectorStore(Long id, Map<String, Class<?>> metadataFields) {
        // 获取模型 + 密钥
        //  调用 validateModel 校验方法，验证该 ID 对应的模型存在且未禁用，并获取模型对象
        AiModel model = validateModel(id);

        // 创建或获取 EmbeddingModel 对象
        //  调用模型工厂类 modelFactory 的 getOrCreateEmbeddingModel 方法，根据模型配置对象获取或创建 Spring AI EmbeddingModel 向量嵌入模型对象
        EmbeddingModel embeddingModel = modelFactory.getOrCreateEmbeddingModel(model);

        // 创建或获取 VectorStore 对象
        //  调用模型工厂类 modelFactory 的 getOrCreateVectorStore 方法，传入向量存储类型、向量嵌入模型、以及元数据字段映射参数，创建或获取向量存储实例并返回
         return modelFactory.getOrCreateVectorStore(QdrantVectorStore.class, embeddingModel, metadataFields);
    }

    @Override
    public com.alibaba.cloud.ai.model.RerankModel getRerankModel(Long id) {
        //  调用 validateModel 校验方法，验证该 ID 对应的模型存在且未被禁用，并获取模型实体对象
        AiModel model = validateModel(id);
        //  调用模型工厂类 modelFactory 的 getOrCreateRerankModel 方法，根据模型实体信息获取或创建重排模型 RerankModel 并返回
        return modelFactory.getOrCreateRerankModel(model);
    }

}