package com.szb.agent.admin.common.context;

import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * WebFlux 响应式上下文持有者，替代MVC RequestContextHolder
 * 用于Feign拦截器、工具类获取当前请求上下文
 */
public class ReactiveContextHolder {

    // 上下文存储key
    public static final String EXCHANGE_KEY = "SERVER_WEB_EXCHANGE";

    /**
     * 存入上下文（全局WebFilter注入）
     */
    public static Mono<Void> setExchange(ServerWebExchange exchange) {
        return Mono.<Void>empty()
                .contextWrite(context -> context.put(EXCHANGE_KEY, exchange));
    }

    /**
     * 获取当前请求上下文（Feign拦截器、任意Mono/Flux中调用）
     */
    public static Mono<ServerWebExchange> getExchange() {
        return Mono.deferContextual(contextView -> 
            Mono.justOrEmpty(contextView.<ServerWebExchange>getOrEmpty(EXCHANGE_KEY))
        );
    }
}
