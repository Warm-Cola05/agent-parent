# 游客与普通用户登录及JWT鉴权机制实现

在智能体（Agent）等面向大众消费者的 AI 应用中，既需要为新用户提供极低门槛的**“游客一键体验”**，也需要为注册用户提供安全的**“账号密码登录”**。系统将这两种登录通道统一收拢，并结合 **JWT 无状态令牌** 与 **Spring WebFlux 响应式上下文**，实现了全异步、高性能的安全鉴权机制。

本节课我们将深入学习游客静默自动注册登录、普通用户账号密码登录认证流程，以及获取用户信息 (`/get-info`) 与安全登出黑名单机制 (`/logout`) 的底实现。

> [!NOTE]
> 针对响应式 WebFlux 中 `ThreadLocal` 穿透失效，以及如何使用全局过滤器 `ReactiveContextFilter` 进行上下文拦截注入等设计，我们将在 **Day 15: 响应式安全过滤器与用户上下文传导** 中作为核心专题进行深度讲解。

---

## 1. 用户双登录通道与 JWT 鉴权流程设计

系统为前端提供了两种认证登录通道，分别应对不同的用户交互场景：

```
                              +---------------------------------------+
                              |            客户端 (Web/App)           |
                              +---------------------------------------+
                                  |                               |
                   (A) 游客一键登录 | /login/guest   (B) 普通用户密码登录 | /login
                                  v                               v
                     +--------------------------+   +--------------------------+
                     |    AdminAuthController   |   |    AdminAuthController   |
                     |  尝试以 guest 账号认证   |   |   提取用户名和明文密码   |
                     +--------------------------+   +--------------------------+
                       | 报错失败                     |                          |
                       v                              |                          |
            [ 静默自动创建 guest 账号 ]                |                          |
                       |                              v                          |
                       +-------------------> +--------------------------+        |
                                             |     AdminUserService     |        |
                                             |   1. 检索数据库用户记录  |        |
                                             |   2. BCrypt 密文哈希比对  |        |
                                             +--------------------------+        |
                                                          |                      |
                                                          v                      |
                                             +--------------------------+        |
                                             |  SecurityFrameworkUtils  | <------+
                                             |      生成 JWT 令牌       |
                                             +--------------------------+
                                                          |
                                                          v
                                             +--------------------------+
                                             |     返回 Token与用户信息  |
                                             +--------------------------+
```

### 1.1 游客静默登录机制 (Guest Flow)
* **业务诉求**：用户点击“一键体验”即可以游客身份进入聊天卡片界面。
* **流程实现**：接口 `/admin/system/auth/login/guest` 接收请求，首先试探性以 `"guest" / "guest"` 发起认证。如果账号不存在（例如新环境冷启动），会捕获报错并通过 `createUser` 方法静默注册 `guest` 账号，再生成 JWT 返回给前端，对用户完全无感。

### 1.2 普通用户账号密码登录机制 (Normal User Flow)
* **业务诉求**：已注册用户通过输入账号（用户名/手机号）与密码完成登录，恢复其历史对话记忆。
* **流程实现**：接口 `/admin/system/auth/login` 接收 `LoginReqVO` 请求，通过用户名查出 `AdminUser` 实体，调用 `BCryptPasswordEncoder` 校验哈希密文一致性，成功后生成 JWT 返回。

---

## 2. JWT 安全校验工具类设计

在 [SecurityFrameworkUtils.java](file:///Users/mj/ideaProjects/agent-parent/agent-admin/src/main/java/com/szb/agent/admin/common/util/SecurityFrameworkUtils.java) 中，我们基于 Hutool JWT 依赖，实现了无状态 Token 的生成与解析逻辑。

### 2.1 核心方法讲解

* **`generateToken(Long userId)`**：
  构建以 `userId` 为核心负载（Payload）的 JWT，并设置过期时间（如当前时间加 12 小时），最后使用 HS256 算法加盐签名生成 Token 字符串。
* **`parseToken(String token)`**：
  验证令牌合法性。调用 `JWTUtil.parseToken(token)` 解析后，首先校验签名是否匹配 `JWT_SECRET`，并调用 `jwt.validate(0)` 校验当前时间戳是否已超出过期时间。通过后提取其中的 `userId`。
* **`getLoginUser()`**：
  在响应式流的任何位置，安全、异步地从 Reactor 上下文中提取已绑定的用户 ID。

---

## 3. 游客与普通用户登录接口实现

### 3.1 游客一键静默登录 `/login/guest`
在 [AdminAuthController.java](file:///Users/mj/ideaProjects/agent-parent/agent-admin/src/main/java/com/szb/agent/admin/controller/admin/AdminAuthController.java#L61-L93) 中，利用异常捕获，实现了对 guest 用户的懒加载创建与密码认证包装：

```java
@PostMapping("/login/guest")
public Mono<CommonResult<LoginRespVO>> loginGuest() {
    return Mono.fromCallable(() -> {
        // 尝试直接用预设的 guest/guest 账号进行登录校验
        return userService.login("guest", "guest");
    })
    .onErrorResume(e -> {
        // 捕获异常（如账号不存在或密码不匹配），说明该系统为首次部署，进行自动创建
        com.szb.agent.admin.controller.admin.vo.UserSaveReqVO saveReq = new com.szb.agent.admin.controller.admin.vo.UserSaveReqVO();
        saveReq.setUsername("guest");
        saveReq.setPassword("guest");
        saveReq.setNickname("游客");
        saveReq.setStatus(0); // 状态为启用
        try {
            userService.createUser(saveReq); // 物理插入 MySQL 数据库
            return Mono.fromCallable(() -> userService.login("guest", "guest"));
        } catch (Exception ex) {
            // 防御性处理：在高并发冷启动时，如因数据库唯一索引冲突报错，再次尝试直接登录
            return Mono.fromCallable(() -> userService.login("guest", "guest"));
        }
    })
    // 由于 BCrypt 密码比对是 CPU 密集型且涉及阻塞的数据库查询，必须切换到弹性线程池运行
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
```

### 3.2 普通用户密码登录 `/login`
在 [AdminAuthController.java](file:///Users/mj/ideaProjects/agent-parent/agent-admin/src/main/java/com/szb/agent/admin/controller/admin/AdminAuthController.java#L36-L56) 中，普通用户传入 `LoginReqVO`，调用服务层通过 `BCryptPasswordEncoder` 进行密码哈希核对，并将计算开销置于 `boundedElastic` 线程池：

```java
@PostMapping("/login")
public Mono<CommonResult<LoginRespVO>> login(@Valid @RequestBody LoginReqVO reqVO) {
    return Mono.fromCallable(() -> 
        userService.login(reqVO.getUsername(), reqVO.getPassword())
    )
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
```

---

## 4. 获取用户信息 (`/get-info`) 与登出黑名单机制 (`/logout`)

### 4.1 获取当前登录用户详情 `/get-info`
当用户刷新页面或初始化进入智能体工作台时，前端需要根据保存在本地的 Token 拉取当前用户的核心信息（如头像、昵称），此时控制器利用反应式管道的 `flatMap` 实现无阻塞查询：

```java
@GetMapping("/get-info")
public Mono<CommonResult<UserInfoRespVO>> getUserInfo() {
    // 1. 从当前 Reactor 订阅的 Context 字典中安全获取已绑定的用户 ID
    Mono<Long> userIdMono = SecurityFrameworkUtils.getLoginUser();
    
    return userIdMono.flatMap(userId -> {
        // 2. 异步查询 MySQL 获取用户明细实体
        AdminUser user = userService.getUser(userId);
        if (user == null) {
            return Mono.just(CommonResult.error(404, "用户不存在"));
        }
        
        // 3. 封装返回 VO
        UserInfoRespVO resp = new UserInfoRespVO();
        resp.setUsername(user.getUsername());
        resp.setNickname(user.getNickname());
        resp.setAvatar(user.getAvatar());
        return Mono.just(CommonResult.success(resp));
    })
    // 4. 空安全防线：若流为空（即未获取到 userId），直接响应 401 并打断请求
    .defaultIfEmpty(CommonResult.error(401, "请先登录"));
}
```

---

### 4.2 安全登出与 Token 动态 Redis 黑名单机制 `/logout`
由于 JWT 是无状态的，一旦颁发，在它的生存期内（如 12 小时）将永久合法。如果用户点击“退出登录”，前端虽然在 LocalStorage 中删除了 Token，但如果在退出前 Token 曾被黑客截获，在剩余有效时间内依然能够伪造请求。

为了解决这一安全隐患，我们采用 **“Redis 动态黑名单防御策略”**：

```java
@PostMapping("/logout")
public Mono<CommonResult<Boolean>> logout() {
    // 1. 获取当前请求交换机 ServerWebExchange
    return ReactiveContextHolder.getExchange()
            .flatMap(exchange -> {
                // 2. 从 HTTP 请求头中提取 Authorization Bearer 令牌
                String token = getHeaderToken(exchange.getRequest());
                if (token != null) {
                    try {
                        // 3. 解析 Token 负载，提取出失效时间戳 (EXPIRES_AT)
                        JWT jwt = JWTUtil.parseToken(token);
                        Object expObj = jwt.getPayload(JWTPayload.EXPIRES_AT);
                        if (expObj != null) {
                            long expSeconds = ((Number) expObj).longValue();
                            // 4. 计算该 Token 距离过期还剩多少毫秒
                            long remainingTimeMillis = (expSeconds * 1000L) - System.currentTimeMillis();
                            if (remainingTimeMillis > 0) {
                                // 5. 将该 Token 存入 Redis，Key 为 "blacklist:" + token，设置存活 TTL 刚好为剩余时间
                                return redisTemplate.opsForValue().set(
                                        "blacklist:" + token, 
                                        "1", 
                                        Duration.ofMillis(remainingTimeMillis)
                                );
                            }
                        }
                    } catch (Exception e) {
                        // 忽略解码错误，容错处理
                    }
                }
                return Mono.just(false);
            })
            // 无论黑名单写入成功与否，均响应成功，保障前端退出体验
            .map(success -> CommonResult.success(true))
            .onErrorResume(e -> Mono.just(CommonResult.success(true)))
            .defaultIfEmpty(CommonResult.success(true));
}
```

#### 黑名单校验校验拦截
在系统最外层的 `ReactiveContextFilter` 中，我们可以在鉴权校验中，首先拿解析到的 Token 去 Redis 查一下是否存在以 `blacklist:` 开头的 Key。
* 如果存在，说明该用户已经点击过退出，该令牌已报废，直接中断调用抛出 `401`。
* 这样设计既保留了 JWT 的无状态高并发优势（平时不依赖 Session DB 校验），又实现了灵活安全的秒级注销能力。

---

## 5. 总结

本节课我们完成了 Agent 平台用户体系的双登录通道与鉴权开发：
* **多登录场景适配**：既支持游客静默降级自动注册登录，也支持普通用户基于 BCrypt 加盐哈希的密码认证。
* **用户信息查询**：通过反应式 `flatMap` 全异步无阻塞地拉取用户详情。
* **Token 黑名单防范**：引入了 Redis 动态生存期黑名单，解决了 JWT 登出后的“吊销拦截难题”。
