package com.szb.agent.admin.config;

import com.szb.agent.admin.common.context.ReactiveContextFilter;
import com.szb.agent.admin.common.minio.MinioAutoConfiguration;
import com.szb.agent.admin.core.AiModelFactory;
import com.szb.agent.admin.core.AiModelFactoryImpl;
import com.szb.agent.admin.core.provider.ChatModelProvider;
import com.szb.agent.admin.tool.BaseTool;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tokenizer.JTokkitTokenCountEstimator;
import org.springframework.ai.tokenizer.TokenCountEstimator;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.ai.vectorstore.qdrant.autoconfigure.QdrantVectorStoreProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

import java.util.List;

/**
 * AI 平台核心组件自动装配配置类
 * <p>
 * 作用：统一装配系统所需的大模型核心工厂、Token 计数估算器、Function Calling 工具回调解析器、
 * 响应式上下文传递 Filter 以及 MinIO 文件对象存储等核心组件。
 */
@Slf4j
@Configuration
@EnableConfigurationProperties({
        QdrantVectorStoreProperties.class, // 自动绑定与解析 application.yaml 中的 Qdrant 向量数据库配置
        WebSearchProperties.class,
})
@Import(MinioAutoConfiguration.class) // 引入导入 MinIO 文件存储自动配置
public class AiAutoConfiguration {

    /**
     * 注册多模型平台 API 客户端工厂单例 Bean (AiModelFactory)
     * <p>
     * 采用策略模式：自动注入容器中所有实现 {@link ChatModelProvider} 的组件（如 DashScopeProvider、DeepSeekProvider），
     * 使得模型工厂支持零代码修改拓展新厂商客户端。
     *
     * @param chatModelProviders 智能体模型构建策略实现组件列表
     * @return AiModelFactory 工厂实例
     */
    @Bean
    public AiModelFactory modelFactory(List<ChatModelProvider> chatModelProviders) {
        return new AiModelFactoryImpl(chatModelProviders);
    }

    /**
     * 注册大模型 Token 数量估算器 (TokenCountEstimator)
     * <p>
     * 默认使用基于 JTokkit (Tiktoken 算法库) 的高效本地估算器，
     * 用于在进行 Prompt 截断与 RAG 向量分片批处理时精准估算 Token 消耗。
     *
     * @return TokenCountEstimator 实例
     */
    @Bean
    @ConditionalOnMissingBean
    public TokenCountEstimator tokenCountEstimator() {
        return new JTokkitTokenCountEstimator();
    }

    /**
     * 注册 Spring AI Function Calling 工具方法回调提供者 (MethodToolCallbackProvider)
     * <p>
     * 将 IOC 容器中所有继承自 {@link BaseTool} 且标注有 @Tool 的自定义工具类 批量转换成 Spring AI 的 ToolCallback
     * 供大语言模型（如通义千问、DeepSeek）在思考过程中精准发起工具调用。
     *
     * @param tools 容器中所有的 Agent 自定义工具 Bean 集合
     * @return MethodToolCallbackProvider 实例
     */
    @Bean
    public MethodToolCallbackProvider methodToolCallbackProvider(List<BaseTool> tools) {
        return MethodToolCallbackProvider.builder()
                .toolObjects(tools.toArray())
                .build();
    }

    /**
     * 注册 Reactor WebFlux 响应式请求上下文过滤器 (ReactiveContextFilter)
     * <p>
     * 作用：在 WebFlux 异步 EventLoop 管道处理过程中，将请求头中的 User-ID、Tenant-ID 等上下文信息
     * 安全绑定到 Reactor Subscriber Context 中，保障全链路响应式调用的数据隔离。
     *
     * @return ReactiveContextFilter 实例
     */
    @Bean
    public ReactiveContextFilter reactiveContextFilter() {
        return new ReactiveContextFilter();
    }
}
