package com.szb.agent.admin.config;

import io.netty.channel.ChannelOption;
import io.netty.handler.timeout.ReadTimeoutHandler;
import io.netty.handler.timeout.WriteTimeoutHandler;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.netty.http.client.HttpClient;
import reactor.netty.resources.ConnectionProvider;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

/**
 * 生产级响应式 WebClient 与 Netty 连接池自动装配配置类
 * <p>
 * 专门针对大模型高并发长连接调用、流式数据推送进行高可用参数定制。
 */
@Slf4j
@Configuration
public class WebClientAutoConfiguration {

    /**
     * 构建定制化 Reactor Netty 专用连接池
     */
    @Bean
    public ConnectionProvider agentLlmConnectionProvider() {
        return ConnectionProvider.builder("agent-llm-pool")
                // 1. 设置连接池允许的最大物理连接数
                .maxConnections(500)
                // 2. 设置等待获取连接的排队队列容量，超出后立即快速失败
                .pendingAcquireMaxCount(1000)
                // 3. 从连接池获取连接的最长等待耗时 (防止因连接池满导致线程永远阻塞)
                .pendingAcquireTimeout(Duration.ofSeconds(15))
                // 4. 连接最大空闲回收时间：设置 45 秒，避开云服务厂商 NAT 网关 60 秒静默掐断策略
                .maxIdleTime(Duration.ofSeconds(45))
                // 5. 连接物理最大生存寿命：超过 5 分钟强制轮换重建，刷新 DNS 并防止潜在泄漏
                .maxLifeTime(Duration.ofMinutes(5))
                // 6. 后台定期对闲置连接进行健康探活清理的轮询间隔
                .evictInBackground(Duration.ofSeconds(30))
                .metrics(true) // 启用连接池 Micrometer 指标监控
                .build();
    }

    /**
     * 装配带有自愈探针与读写超时保护的底层 Netty HttpClient
     */
    @Bean
    public HttpClient agentLlmHttpClient(ConnectionProvider agentLlmConnectionProvider) {
        return HttpClient.create(agentLlmConnectionProvider)
                // 开启 TCP 层面的底层 KeepAlive 保活探针
                .option(ChannelOption.SO_KEEPALIVE, true)
                // 禁用 Nagle 算法，降低实时交互网络包的延迟
                .option(ChannelOption.TCP_NODELAY, true)
                // TCP 握手建立连接超时设为 10 秒
                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, 10000)
                // 针对大模型长响应，配置灵活的读写管道超时
                .doOnConnected(conn -> conn
                        .addHandlerLast(new ReadTimeoutHandler(120, TimeUnit.SECONDS))
                        .addHandlerLast(new WriteTimeoutHandler(30, TimeUnit.SECONDS)))
                .compress(true); // 自动开启 Gzip/Deflate 解压缩
    }

    /**
     * 注册全局通用的 WebClient.Builder 实例
     * <p>
     * 供 Spring AI 的 DeepSeekApi、OpenAiApi 以及自定义 WebSearchClient 统一注入使用。
     */
    @Bean
    @Primary
    public WebClient.Builder customWebClientBuilder(HttpClient agentLlmHttpClient) {
        return WebClient.builder()
                .clientConnector(new ReactorClientHttpConnector(agentLlmHttpClient))
                .codecs(configurer -> configurer.defaultCodecs()
                        // 将响应体内存缓冲上限提升至 16MB (避免大批量 Prompt 或大文档解析时报 DataBufferLimitException)
                        .maxInMemorySize(16 * 1024 * 1024));
    }
}
