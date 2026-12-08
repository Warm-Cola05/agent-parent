package com.szb.agent.admin.common.util;

import cn.hutool.jwt.JWT;
import cn.hutool.jwt.JWTUtil;
import cn.hutool.jwt.JWTPayload;
import reactor.core.publisher.Mono;

import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * 安全框架工具类
 * 用于获取当前登录用户、Token 解析
 */
public class SecurityFrameworkUtils {

    public static final String CONTEXT_KEY_USER_ID = "user-id";

    /**
     * JWT 签名密钥（至少 256 位 / 32 字节）
     */
    public static final byte[] JWT_SECRET = "szb_agent_platform_jwt_secret_key_2026".getBytes();

    /**
     * 获取当前登录用户 ID (响应式)
     */
    public static Mono<Long> getLoginUser() {
        return Mono.deferContextual(contextView -> 
            Mono.justOrEmpty(contextView.getOrEmpty(CONTEXT_KEY_USER_ID))
        );
    }

    /**
     * 校验并解析 Token，返回用户 ID
     */
    public static Long parseToken(String token) {
        if (token == null || token.trim().isEmpty()) {
            return null;
        }
        try {
            JWT jwt = JWTUtil.parseToken(token);
            if (jwt.setKey(JWT_SECRET).verify() && jwt.validate(0)) {
                Object userIdObj = jwt.getPayload("userId");
                if (userIdObj != null) {
                    return ((Number) userIdObj).longValue();
                }
            }
        } catch (Exception e) {
            // Ignore decoding failure
        }
        return null;
    }

    /**
     * 生成 Token (存活时间 12 小时)
     */
    public static String generateToken(Long userId) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("userId", userId);
        payload.put(JWTPayload.EXPIRES_AT, new Date(System.currentTimeMillis() + 12 * 60 * 60 * 1000L));
        return JWTUtil.createToken(payload, JWT_SECRET);
    }
}
