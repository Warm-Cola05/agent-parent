package com.szb.agent.admin.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;

/**
 * Spring WebFlux 安全控制配置类
 * <p>
 * 作用：在响应式 WebFlux (Netty) 体系下配置 Spring Security 过滤器链。
 * 主要用于放行全量 REST API/SSE 接口、禁用默认的表单重定向与 CSRF 防护，
 * 方便后续交由业务层自定义过滤器 (如 {@link com.szb.agent.admin.common.context.ReactiveContextFilter}) 进行鉴权。
 */
@Configuration
@EnableWebFluxSecurity
public class SecurityConfiguration {

    /**
     * 构建响应式安全 Web 过滤器链 (SecurityWebFilterChain)
     *
     * @param http WebFlux 安全配置构建器
     * @return 响应式安全过滤器链 Bean
     */
    @Bean
    public SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http) {
        return http
                // 1. 禁用 CSRF 跨站请求伪造防护 (由于无状态 API/SSE 场景不需要基于 Cookie 的 CSRF 校验)
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                // 2. 配置请求授权策略：放行所有 HTTP 请求交换 (Exchange)，交由上层业务 Filter 进行鉴权
                .authorizeExchange(exchanges -> exchanges
                        .anyExchange().permitAll()
                )
                // 3. 禁用 Spring Security 默认的 HTML 表单登录重定向
                .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
                // 4. 禁用 HTTP Basic 弹窗认证方式
                .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
                // 5. 构建生成响应式 Security 过滤器链
                .build();
    }
}
