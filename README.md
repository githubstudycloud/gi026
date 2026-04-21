# Enterprise Framework — Spring Boot 4.x

> 企业级 Spring Boot 4.x 脚手架框架，面向 Java 21+，提供开箱即用的安全、缓存、消息、监控等能力。

---

## 模块总览

```
enterprise-framework/
├── enterprise-common       # 公共基础：DTO、异常、工具类、基础实体
├── enterprise-security     # 安全层：JWT、Spring Security 6、RBAC
├── enterprise-web          # Web 层：全局异常、TraceId、AOP 操作日志
├── enterprise-data         # 数据层：JPA 审计、MyBatis-Plus、Flyway
├── enterprise-cache        # 缓存层：Caffeine L1 + Redis L2 多级缓存
├── enterprise-message      # 消息层：Kafka 生产消费、事件总线
├── enterprise-monitor      # 监控层：Actuator、Prometheus、OTel Tracing
├── enterprise-relay        # 第三方服务中转：单出口网关 + 内网 SDK
└── enterprise-sample       # 示例应用：完整 User CRUD + 认证
```

---

## 快速开始

### 环境要求

| 工具 | 版本 |
|------|------|
| JDK | 21+ |
| Maven | 3.9+ |
| Redis | 7.x |
| Kafka | 3.x（可选） |
| MySQL | 8.x（示例用 H2） |

### 克隆并启动示例

```bash
# 克隆
git clone https://github.com/githubstudycloud/gi026.git
cd gi026

# 编译（跳过测试快速验证）
mvn clean package -DskipTests

# 启动示例应用
cd enterprise-framework/enterprise-sample
mvn spring-boot:run
```

示例应用启动后访问：
- **Swagger UI**: http://localhost:8080/doc.html
- **Health Check**: http://localhost:8080/actuator/health
- **Prometheus**: http://localhost:8080/actuator/prometheus

### 默认账号

```
用户名: admin
密码:   Admin@123456
角色:   ADMIN
```

---

## 模块使用

### 在你的应用中引入

```xml
<dependency>
    <groupId>com.enterprise</groupId>
    <artifactId>enterprise-web</artifactId>
</dependency>
<dependency>
    <groupId>com.enterprise</groupId>
    <artifactId>enterprise-data</artifactId>
</dependency>
<dependency>
    <groupId>com.enterprise</groupId>
    <artifactId>enterprise-cache</artifactId>
</dependency>
```

所有模块均提供 Spring Boot AutoConfiguration，**无需额外 `@Import`**。

---

## 特性速览

### 统一响应体

```java
// 成功
return Result.ok(data);

// 失败
return Result.fail(ResultCode.NOT_FOUND);

// 自定义
return Result.fail(1001, "自定义错误");
```

响应格式：
```json
{
  "code": 200,
  "message": "Success",
  "data": { ... },
  "timestamp": 1745200000000,
  "traceId": "a1b2c3d4"
}
```

### JWT 认证

```bash
# 登录获取 Token
curl -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"Admin@123456"}'

# 使用 Token
curl http://localhost:8080/api/v1/users \
  -H "Authorization: Bearer <access_token>"
```

### 操作日志注解

```java
@OperationLog(module = "ORDER", action = "CREATE", recordParams = true)
public Order createOrder(CreateOrderRequest req) { ... }
```

### 分布式 ID + TraceId

每个请求自动注入 `X-Trace-Id` Header，贯穿整个请求链路，支持在日志中追踪：
```
2026-04-21 10:00:00.123 [http-1] INFO [a1b2c3d4e5f6] c.e.s.UserService - User created: id=1
```

---

## 配置参考

```yaml
security:
  jwt:
    secret: your-256-bit-secret    # 生产必须修改
    access-ttl-seconds: 1800       # access token 30分钟
    refresh-ttl-seconds: 604800    # refresh token 7天
```

---

## 文档目录

- [架构设计](docs/architecture.md)
- [模块详解](docs/modules.md)
- [安全机制](docs/security.md)
- [快速接入指南](docs/quick-start.md)
- [部署运维](docs/deployment.md)
- [开发规范](docs/conventions.md)

---

## License

Apache 2.0
