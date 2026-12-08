package com.szb.agent.admin.common.context;

import com.szb.agent.admin.common.util.SecurityFrameworkUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/**
 * 请求到达，先把exchange写入Reactor上下文
 * 后续所有Controller、Service拦截器都能读取到
 */
@Slf4j
@Component
@Order(-100) // 优先级最高，最先执行
public class ReactiveContextFilter implements WebFilter {


    @Override
    public @NonNull Mono<Void> filter(@NonNull ServerWebExchange exchange, @NonNull WebFilterChain chain) {
        String path = exchange.getRequest().getURI().getPath();
        log.info("[ReactiveContextFilter] path: {}, headers: {}", path, exchange.getRequest().getHeaders());
        
        // 1. 从 Header 中获取 standard OAuth2 Authorization: Bearer <token>
        String token = null;
        String authHeader = exchange.getRequest().getHeaders().getFirst("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            token = authHeader.substring(7);
        }
        
        Long userId = SecurityFrameworkUtils.parseToken(token);
        if (userId == null) {
            String userIdStr = exchange.getRequest().getHeaders().getFirst("user-id");
            if (userIdStr == null) {
                userIdStr = exchange.getRequest().getHeaders().getFirst("X-User-Id");
            }
            if (userIdStr != null) {
                try {
                    userId = Long.valueOf(userIdStr);
                } catch (NumberFormatException ignored) {}
            }
        }
        log.info("[ReactiveContextFilter] path: {}, resolved userId: {}", path, userId);

        // 2. 如果解析到用户，注入请求头并写入 Reactor Context
        Mono<Void> filterMono;
        if (userId != null) {
            org.springframework.http.server.reactive.ServerHttpRequest newRequest = exchange.getRequest().mutate()
                    .header("user-id", String.valueOf(userId))
                    .header("X-User-Id", String.valueOf(userId))
                    .build();
            exchange = exchange.mutate().request(newRequest).build();
            
            final Long finalUserId = userId;
            filterMono = chain.filter(exchange)
                    .contextWrite(context -> context.put(SecurityFrameworkUtils.CONTEXT_KEY_USER_ID, finalUserId));
        } else {
            filterMono = chain.filter(exchange);
        }

        final ServerWebExchange finalExchange = exchange;
        return filterMono.contextWrite(context -> context.put(ReactiveContextHolder.EXCHANGE_KEY, finalExchange));
    }
}
