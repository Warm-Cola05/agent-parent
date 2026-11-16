package com.szb.agent.admin.controller.admin;

import cn.hutool.jwt.JWT;
import cn.hutool.jwt.JWTPayload;
import cn.hutool.jwt.JWTUtil;
import com.szb.agent.admin.common.context.ReactiveContextHolder;
import com.szb.agent.admin.common.pojo.CommonResult;
import com.szb.agent.admin.common.util.SecurityFrameworkUtils;
import com.szb.agent.admin.domain.AdminUser;
import com.szb.agent.admin.service.AdminUserService;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.Duration;

/**
 * 管理后台 - 认证授权
 */
@RestController
@RequestMapping("/admin/system/auth")
public class AdminAuthController {

    @Resource
    private AdminUserService userService;

    @Resource(name = "reactiveStringRedisTemplate")
    private ReactiveStringRedisTemplate redisTemplate;

    /**
     * 用户登录接口
     * @param reqVO 登录请求参数，包含用户名和密码
     * @return 登录响应结果，包含 Token 和用户基本信息
     */
    @PostMapping("/login")
    public Mono<CommonResult<LoginRespVO>> login(@Valid @RequestBody LoginReqVO reqVO) {
        return Mono.fromCallable(() -> userService.login(reqVO.getUsername(), reqVO.getPassword()))
                .subscribeOn(Schedulers.boundedElastic())
                .map(user -> {
                    String token = SecurityFrameworkUtils.generateToken(user.getId());
                    
                    LoginRespVO resp = new LoginRespVO();
                    resp.setToken(token);
                    resp.setUserId(user.getId());
                    resp.setUsername(user.getUsername());
                    resp.setNickname(user.getNickname());
                    resp.setAvatar(user.getAvatar());
                    return CommonResult.success(resp);
                });
    }

    /**
     * 游客登录接口
     */
    @PostMapping("/login/guest")
    public Mono<CommonResult<LoginRespVO>> loginGuest() {
        return Mono.fromCallable(() -> {
            // 尝试直接用 guest 账号登录
            return userService.login("guest", "guest");
        })
        .onErrorResume(e -> {
            // 如果报错，说明 guest 账号不存在，自动创建
            com.szb.agent.admin.controller.admin.vo.UserSaveReqVO saveReq = new com.szb.agent.admin.controller.admin.vo.UserSaveReqVO();
            saveReq.setUsername("guest");
            saveReq.setPassword("guest");
            saveReq.setNickname("游客");
            saveReq.setStatus(0);
            try {
                userService.createUser(saveReq);
                return Mono.fromCallable(() -> userService.login("guest", "guest"));
            } catch (Exception ex) {
                // 如果并发冲突或者其他报错，再次尝试直接登录
                return Mono.fromCallable(() -> userService.login("guest", "guest"));
            }
        })
        .subscribeOn(Schedulers.boundedElastic())
        .map(user -> {
            String token = SecurityFrameworkUtils.generateToken(user.getId());
            LoginRespVO resp = new LoginRespVO();
            resp.setToken(token);
            resp.setUserId(user.getId());
            resp.setUsername(user.getUsername());
            resp.setNickname(user.getNickname());
            resp.setAvatar(user.getAvatar());
            return CommonResult.success(resp);
        });
    }

    /**
     * 获取当前登录用户的信息
     * @return 用户基本信息响应结果
     */
    @GetMapping("/get-info")
    public Mono<CommonResult<UserInfoRespVO>> getUserInfo() {
        Mono<Long> userIdMono = SecurityFrameworkUtils.getLoginUser();
        return userIdMono.flatMap(userId -> {
            AdminUser user = userService.getUser(userId);
            if (user == null) {
                return Mono.just(CommonResult.<UserInfoRespVO>error(404, "用户不存在"));
            }
            
            UserInfoRespVO resp = new UserInfoRespVO();
            resp.setUsername(user.getUsername());
            resp.setNickname(user.getNickname());
            resp.setAvatar(user.getAvatar());
            return Mono.just(CommonResult.success(resp));
        }).defaultIfEmpty(CommonResult.<UserInfoRespVO>error(401, "请先登录"));
    }

    /**
     * 用户登出接口，将当前的 Token 加入黑名单
     * @return 登出操作结果
     */
    @PostMapping("/logout")
    public Mono<CommonResult<Boolean>> logout() {
        return ReactiveContextHolder.getExchange()
                .flatMap(exchange -> {
                    String token = getHeaderToken(exchange.getRequest());
                    if (token != null) {
                        try {
                            JWT jwt = JWTUtil.parseToken(token);
                            Object expObj = jwt.getPayload(JWTPayload.EXPIRES_AT);
                            if (expObj != null) {
                                long expSeconds = ((Number) expObj).longValue();
                                long remainingTimeMillis = (expSeconds * 1000L) - System.currentTimeMillis();
                                if (remainingTimeMillis > 0) {
                                    return redisTemplate.opsForValue().set("blacklist:" + token, "1", Duration.ofMillis(remainingTimeMillis));
                                }
                            }
                        } catch (Exception e) {
                            // ignore parsing failure, just return success
                        }
                    }
                    return Mono.just(false);
                })
                .map(success -> CommonResult.success(true))
                .onErrorResume(e -> Mono.just(CommonResult.success(true)))
                .defaultIfEmpty(CommonResult.success(true));
    }

    private String getHeaderToken(ServerHttpRequest request) {
        String token = null;
        String authHeader = request.getHeaders().getFirst("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            token = authHeader.substring(7);
        }
        return token;
    }

    // ========== DTO / VO Classes ==========

    @Data
    public static class LoginReqVO {
        @NotEmpty(message = "用户名不能为空")
        private String username;
        @NotEmpty(message = "密码不能为空")
        private String password;
    }

    @Data
    public static class LoginRespVO {
        private String token;
        private Long userId;
        private String username;
        private String nickname;
        private String avatar;
    }

    @Data
    public static class UserInfoRespVO {
        private String username;
        private String nickname;
        private String avatar;
    }
}
