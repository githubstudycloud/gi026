# 模块详解

## enterprise-common

公共基础模块，所有模块均依赖此模块，**不依赖 Spring MVC / Security**。

### 核心类

| 类 | 描述 |
|----|------|
| `Result<T>` | 统一响应体，含 `ok()` / `fail()` 工厂方法 |
| `ResultCode` | 业务状态码枚举（HTTP 语义 + 业务扩展）|
| `PageResult<T>` | 分页结果，含总数、当前页、是否有下一页 |
| `BaseEntity` | JPA 基础实体：id、审计字段、deleted、version |
| `BusinessException` | 业务异常基类，携带 code |
| `ResourceNotFoundException` | 资源不存在异常 |
| `JsonUtils` | Jackson 工具，线程安全单例 |
| `IdUtils` | UUID / TraceId 生成 |
| `AppConstants` | 全局常量（Header名、MDC键、分页默认值）|

### 注解

| 注解 | 作用 |
|------|------|
| `@OperationLog` | 标记方法记录操作日志（AOP 切入点）|
| `@RateLimit` | 声明接口限流（count/period/key）|
| `@Idempotent` | 幂等控制（基于 X-Request-Id 或自定义 key）|

---

## enterprise-security

### 认证流程

```
1. 客户端携带 Authorization: Bearer <token>
2. JwtAuthenticationFilter 解析 token → 验证签名 → 提取 claims
3. 构造 JwtAuthenticationToken 放入 SecurityContext
4. Controller 通过 @PreAuthorize 或 SecurityContextHolder 获取用户信息
```

### 关键配置

```yaml
security:
  jwt:
    secret: <min 256-bit key>
    access-ttl-seconds: 1800    # 30 minutes
    refresh-ttl-seconds: 604800 # 7 days
```

### 公开路径白名单（默认）

```
/actuator/health
/actuator/info
/v3/api-docs/**
/swagger-ui/**
/doc.html
/api/v*/auth/login
/api/v*/auth/register
/api/v*/auth/refresh
/api/v*/public/**
```

### RBAC 方法级权限

```java
// 需要 ADMIN 角色
@PreAuthorize("hasRole('ADMIN')")

// ADMIN 或本人
@PreAuthorize("hasRole('ADMIN') or #id == authentication.principal")

// 需要特定权限
@PreAuthorize("hasAuthority('user:delete')")
```

---

## enterprise-web

### TraceId 链路追踪

每个请求自动生成或传播 `X-Trace-Id` Header，注入 MDC：

```java
// 日志自动携带 traceId
log.info("Processing request"); 
// → 2026-04-21 10:00:00 INFO [a1b2c3d4] UserService - Processing request
```

### 全局异常处理

`GlobalExceptionHandler` 捕获所有异常，映射到合适的 HTTP 状态码和 `Result` 响应：

| 异常类型 | HTTP 状态 | 业务码 |
|---------|-----------|--------|
| `ResourceNotFoundException` | 404 | 1001 |
| `BusinessException` | 400 | 自定义 |
| `MethodArgumentNotValidException` | 422 | 422 |
| `Exception` (未知) | 500 | 500 |

### 操作日志切面

```java
@OperationLog(module = "USER", action = "CREATE", recordParams = true)
public UserDto.Response createUser(UserDto.CreateRequest req) { ... }
```

输出（JSON 结构化日志）：
```
[OP] traceId=xxx userId=1 module=USER action=CREATE elapsed=23ms params={...}
```

---

## enterprise-data

### JPA 审计

继承 `BaseEntity` 后，以下字段**自动填充**：

| 字段 | 触发时机 |
|------|---------|
| `createdAt` | INSERT |
| `updatedAt` | INSERT + UPDATE |
| `createdBy` | INSERT（从 SecurityContext 获取用户名）|
| `updatedBy` | INSERT + UPDATE |

### Flyway 数据库迁移

迁移脚本放置于 `src/main/resources/db/migration/`：

```
V1__init_schema.sql
V2__add_audit_table.sql
V3__user_add_index.sql
```

**命名规则**: `V{版本}__{描述}.sql`，版本号单调递增。

### MyBatis-Plus 分页

```java
Page<User> page = new Page<>(1, 20);
IPage<User> result = userMapper.selectPage(page, Wrappers.<User>query().eq("deleted", false));
```

---

## enterprise-cache

### 多级缓存使用

```java
// L1 (Caffeine) 缓存，本地 JVM 内，5分钟过期
@Cacheable(cacheManager = "caffeineCacheManager", value = "user", key = "#id")
public UserDto.Response getUser(Long id) { ... }

// L2 (Redis) 缓存，分布式，30分钟过期
@Cacheable(cacheManager = "redisCacheManager", value = "user", key = "#id")
public UserDto.Response getUser(Long id) { ... }

// 失效
@CacheEvict(value = "user", key = "#id")
public void updateUser(Long id, ...) { ... }
```

### RedisService

提供类型安全的 Redis 操作封装：

```java
// 存储
redisService.set("key", value, Duration.ofMinutes(10));

// 读取
Optional<String> val = redisService.get("key");

// 原子自增（计数器/限流）
Long count = redisService.increment("rate:user:1");

// 哈希
redisService.hashSet("user:1", "name", "Alice");
```

---

## enterprise-message

### 发布事件

```java
// 异步发布（fire-and-forget）
eventPublisher.publishAsync(TOPIC_USER_EVENTS, String.valueOf(userId), event);

// 带回调
eventPublisher.publish(TOPIC_ORDER_EVENTS, orderId, event)
    .whenComplete((result, ex) -> { ... });
```

### 消费事件

```java
@Component
public class UserEventConsumer {

    @KafkaListener(topics = KafkaAutoConfiguration.TOPIC_USER_EVENTS,
                   groupId = "${spring.application.name}")
    public void handle(ConsumerRecord<String, Object> record, Acknowledgment ack) {
        try {
            log.info("Received user event: {}", record.value());
            // 处理业务
            ack.acknowledge();
        } catch (Exception e) {
            log.error("Failed to process user event", e);
            // 错误后重试2次，最终进 DLQ
        }
    }
}
```

### 预置 Topic

| Topic | 分区 | 用途 |
|-------|------|------|
| `enterprise.user.events` | 6 | 用户领域事件 |
| `enterprise.order.events` | 6 | 订单领域事件 |
| `enterprise.notification` | 3 | 通知推送 |
| `enterprise.audit.log` | 3 | 审计日志（compact）|

---

## enterprise-monitor

### 暴露端点

```yaml
management:
  endpoints:
    web:
      exposure:
        include: health,info,metrics,prometheus,loggers
```

### 自定义指标

```java
@Component
public class OrderMetrics {
    
    private final Counter orderCreated;
    private final Timer orderProcessTime;

    public OrderMetrics(MeterRegistry registry) {
        this.orderCreated = Counter.builder("order.created.total")
                .tag("type", "normal")
                .register(registry);
        this.orderProcessTime = Timer.builder("order.process.duration")
                .register(registry);
    }

    public void recordOrderCreated() {
        orderCreated.increment();
    }

    public void recordProcessTime(Runnable task) {
        orderProcessTime.record(task);
    }
}
```

### Prometheus 指标查询示例

```promql
# 请求速率（QPS）
rate(http_server_requests_seconds_count[1m])

# P99 延迟
histogram_quantile(0.99, rate(http_server_requests_seconds_bucket[5m]))

# JVM 堆内存使用
jvm_memory_used_bytes{area="heap"}

# 活跃线程数
jvm_threads_live_threads
```
