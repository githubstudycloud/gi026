# 安全机制详解

## JWT 认证流程

```
┌─────────┐       POST /api/v1/auth/login        ┌─────────────┐
│  Client  │ ───────────────────────────────────▶ │   Server    │
│          │  { username, password }               │             │
│          │                                       │ 1.验证密码  │
│          │ ◀─────────────────────────────────── │ 2.生成JWT   │
│          │  { accessToken, refreshToken }        │             │
└─────────┘                                        └─────────────┘

┌─────────┐  GET /api/v1/users Authorization: Bearer <token>
│  Client  │ ─────────────────────────────────────▶ ┌─────────────┐
│          │                                          │ JWT Filter  │
│          │                                          │ 1.验证签名  │
│          │                                          │ 2.检查过期  │
│          │                                          │ 3.注入上下文│
│          │ ◀──────────────────────────────────────  └─────────────┘
│          │  { code:200, data: [...] }
└─────────┘
```

## Token 结构

### Access Token Payload

```json
{
  "iss": "enterprise-sample",
  "sub": "1",
  "uid": 1,
  "username": "admin",
  "roles": ["ADMIN"],
  "type": "access",
  "iat": 1745200000,
  "exp": 1745201800
}
```

### Refresh Token Payload

```json
{
  "iss": "enterprise-sample",
  "sub": "1",
  "uid": 1,
  "type": "refresh",
  "iat": 1745200000,
  "exp": 1745804800
}
```

## 密码安全

使用 BCrypt(cost=12) 哈希：

```java
// 加密（注册时）
String hash = passwordEncoder.encode(rawPassword);

// 验证（登录时）
boolean match = passwordEncoder.matches(rawPassword, storedHash);
```

BCrypt cost=12 在现代硬件上约需 200-500ms，有效防止暴力破解。

## RBAC 角色体系

```
系统角色:
  ADMIN   - 超级管理员，拥有所有权限
  MANAGER - 业务管理员，管理业务数据
  USER    - 普通用户，只能操作自己的数据

权限粒度 (可扩展):
  user:create / user:read / user:update / user:delete
  order:create / order:read / ...
```

## 接口安全配置

### 路径级别（SecurityFilterChain）

```java
.authorizeHttpRequests(auth -> auth
    .requestMatchers("/api/v*/public/**").permitAll()
    .requestMatchers("/api/v*/admin/**").hasRole("ADMIN")
    .anyRequest().authenticated())
```

### 方法级别（@PreAuthorize）

```java
@PreAuthorize("hasRole('ADMIN')")
public void deleteUser(...) {}

@PreAuthorize("hasRole('ADMIN') or #id == authentication.principal")
public UserDto.Response getUser(Long id) {}

@PreAuthorize("hasAuthority('user:export')")
public byte[] exportUsers() {}
```

## 安全加固建议

### 生产环境必做

1. **更换 JWT Secret**
   ```yaml
   security.jwt.secret: ${JWT_SECRET}  # 从环境变量或 Vault 注入
   ```

2. **启用 HTTPS**（通过 Nginx/Gateway，不在应用层终止）

3. **限制 Actuator 访问**
   ```yaml
   management:
     endpoints:
       web:
         exposure:
           include: health,info  # 只暴露必要端点
     endpoint:
       health:
         show-details: never     # 不暴露详细信息
   ```

4. **配置 CORS 白名单**
   ```java
   config.setAllowedOriginPatterns(List.of("https://yourdomain.com"));
   ```

5. **添加安全响应头**（通过 Nginx）
   ```nginx
   add_header X-Content-Type-Options nosniff;
   add_header X-Frame-Options SAMEORIGIN;
   add_header X-XSS-Protection "1; mode=block";
   add_header Content-Security-Policy "default-src 'self'";
   add_header Strict-Transport-Security "max-age=31536000; includeSubDomains";
   ```

6. **SQL 注入防护**
   - 使用 JPA 参数绑定 / MyBatis `#{}` 占位符
   - 永远不要拼接 SQL 字符串

7. **速率限制**（在 Gateway 层）
   ```yaml
   spring:
     cloud:
       gateway:
         default-filters:
           - name: RequestRateLimiter
             args:
               redis-rate-limiter.replenishRate: 100
               redis-rate-limiter.burstCapacity: 200
   ```

## 常见安全漏洞防范

| 漏洞 | 防范措施 |
|------|---------|
| SQL 注入 | JPA/MyBatis 参数绑定，禁止字符串拼接 |
| XSS | Spring 默认 HTML 转义，Content-Security-Policy Header |
| CSRF | Stateless JWT，无 Cookie，无需 CSRF Token |
| 敏感信息泄露 | 响应不返回 password，错误信息不暴露内部细节 |
| 暴力破解 | BCrypt cost=12 + 登录失败次数限制 |
| JWT 伪造 | 强 Secret（256bit+）或 RS256 非对称签名 |
| IDOR | @PreAuthorize 验证资源归属 |
