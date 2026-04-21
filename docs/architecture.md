# 架构设计文档

## 整体架构

```
┌─────────────────────────────────────────────────────────────────┐
│                        Client (Browser / App)                    │
└─────────────────────┬───────────────────────────────────────────┘
                       │ HTTPS
┌─────────────────────▼───────────────────────────────────────────┐
│                     API Gateway / Nginx                          │
│                  (TLS终止 / 负载均衡 / 限流)                       │
└─────────────────────┬───────────────────────────────────────────┘
                       │
┌─────────────────────▼───────────────────────────────────────────┐
│                   Spring Boot 4.x 应用层                         │
│  ┌───────────┐  ┌──────────┐  ┌──────────┐  ┌───────────────┐  │
│  │  Web 层   │  │ 安全层   │  │ 业务层   │  │   监控层      │  │
│  │ (Filter   │  │ (JWT/    │  │(Service/ │  │(Actuator/     │  │
│  │ /AOP/     │  │ RBAC)    │  │ Domain)  │  │ Prometheus)   │  │
│  │ Handler)  │  │          │  │          │  │               │  │
│  └───────────┘  └──────────┘  └──────────┘  └───────────────┘  │
└─────────────────────────────────────────────────────────────────┘
        │                    │                    │
┌───────▼──────┐  ┌──────────▼─────┐  ┌─────────▼────────────────┐
│    MySQL 8   │  │   Redis 7      │  │   Kafka 3                 │
│ (主数据存储)  │  │ (缓存/会话/锁)  │  │ (异步事件 / 审计日志)     │
└──────────────┘  └────────────────┘  └──────────────────────────┘
```

## 分层说明

### 请求处理链

```
Request
  → TraceIdFilter (注入 traceId 到 MDC)
  → CorsFilter (跨域处理)
  → JwtAuthenticationFilter (解析 JWT → SecurityContext)
  → DispatcherServlet
  → Controller
    → @OperationLogAspect (AOP 前后日志)
    → Service (业务逻辑)
      → Repository / Cache
  → GlobalExceptionHandler (统一异常转换)
  → TraceId 写入响应头
Response
```

### 模块依赖关系

```
enterprise-sample
    ├── enterprise-web
    │       ├── enterprise-security
    │       │       └── enterprise-common
    │       └── enterprise-common
    ├── enterprise-data
    │       └── enterprise-common
    ├── enterprise-cache
    │       └── enterprise-common
    ├── enterprise-message
    │       └── enterprise-common
    └── enterprise-monitor
            └── enterprise-common
```

## 核心设计原则

### 1. 统一响应 (Result Pattern)

所有 API 返回 `Result<T>`，包含固定字段：`code / message / data / timestamp / traceId`。

```
HTTP 状态码  → 反映传输层错误（4xx/5xx）
code 字段   → 反映业务错误（200/1001/1002...）
```

### 2. 无状态认证 (Stateless JWT)

- 服务端**不存储 Session**，水平扩容零代价
- Access Token 短期有效（30分钟），Refresh Token 长期有效（7天）
- Refresh Token 存 Redis，支持主动吊销

### 3. 多级缓存策略

```
Read  → L1 Caffeine (命中率高，~1ms)
      → L2 Redis    (分布式共享，~5ms)
      → DB          (兜底)

Write → 同步写 DB
      → 异步失效 L2 Redis
      → 本地 L1 自动过期（TTL 兜底）
```

### 4. 软删除 + 乐观锁

所有业务实体继承 `BaseEntity`：
- `deleted = true` 逻辑删除，保留历史数据
- `version` 字段乐观锁，防止并发覆盖
- `created_at/updated_at/created_by/updated_by` JPA 审计自动填充

### 5. 事件驱动架构

```
Service ──publish──→ Kafka Topic ──subscribe──→ Consumer Handler
                                                    └→ 异步处理（邮件、通知、统计）
```

业务主链路不阻塞，保证核心接口 P99 < 50ms。

## 并发模型

Spring Boot 4.x 支持 **Virtual Threads (Project Loom)**，配置方式：

```yaml
spring:
  threads:
    virtual:
      enabled: true
```

启用后每个请求使用虚拟线程处理，IO 密集型场景吞吐量大幅提升，无需调整线程池大小。

## 可观测性三要素

| 能力 | 实现 | 端点 |
|------|------|------|
| Metrics | Micrometer + Prometheus | `/actuator/prometheus` |
| Tracing | OTel SDK + OTLP 导出 | 对接 Jaeger / Zipkin |
| Logging | Logback + MDC(traceId) | 结构化日志 → ELK/Loki |
