package com.szb.agent.admin.util;

import lombok.extern.slf4j.Slf4j;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.util.retry.Retry;

import java.time.Duration;
import java.util.function.Supplier;

/**
 * 响应式长连接流与大模型网络调用容错工具类
 */
@Slf4j
public class ReactiveStreamUtils {

    /**
     * 为响应式数据流挂载 SSE 心跳保活脉冲（防止 Nginx/SLB 代理闲置超时掐断长连接）
     *
     * @param sourceStream 原始业务响应流
     * @param interval     心跳间隔时长（例如 15 秒）
     * @param pingSupplier 心跳保活帧生成器
     * @param <T>          数据元素类型
     * @return 挂载了心跳探针的增强流
     */
    public static <T> Flux<T> attachKeepAlivePing(Flux<T> sourceStream, Duration interval, Supplier<T> pingSupplier) {
        return sourceStream.publish(shared -> {
            Flux<T> heartbeatStream = Flux.interval(interval)
                    .map(tick -> pingSupplier.get())
                    .takeUntilOther(shared.ignoreElements().then(Mono.just(true)));

            return Flux.merge(shared, heartbeatStream);
        });
    }

    /**
     * 面向上游大模型调用的指数退避加抖动重试包装器
     * <p>
     * 自动捕获 HTTP 429 (限流) 以及 502/503/504 (网关临时不可用) 进行重试，防止惊群效应打崩系统。
     *
     * @param sourceMono 原始大模型调用 Publisher
     * @param <T>        响应类型
     * @return 具备容错重试保护的 Mono
     */
    public static <T> Mono<T> executeWithRetry(Mono<T> sourceMono) {
        return sourceMono.retryWhen(
                Retry.backoff(3, Duration.ofSeconds(2))
                        .maxBackoff(Duration.ofSeconds(10))
                        .jitter(0.5)
                        .filter(throwable -> {
                            if (throwable instanceof WebClientResponseException ex) {
                                int status = ex.getStatusCode().value();
                                return status == 429 || status == 502 || status == 503 || status == 504;
                            }
                            return false;
                        })
                        .doBeforeRetry(retrySignal -> log.warn(
                                "检测到大模型服务抛出限流或临时不可用，正在发起第 {} 次退避重试，原因: {}",
                                retrySignal.totalRetries() + 1,
                                retrySignal.failure().getMessage()
                        ))
        );
    }
}
