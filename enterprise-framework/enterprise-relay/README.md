# Enterprise Relay — 第三方服务中转网关

> 场景：生产集群中**只有一台机器能访问外网或第三方服务**，其他内网机器需通过它代为调用。
> 目标：提供一个安全、可观测、可限流、可熔断的**统一中转出口**，并配套一份让内网应用"透明使用"的 SDK。

---

## 1. 总体架构

```
┌───────────────────────────────────────────────────────────┐
│                        内部网络                            │
│                                                           │
│   ┌──────────────┐   ┌──────────────┐   ┌──────────────┐ │
│   │ App-A (internal) │ │ App-B (internal) │ │ App-C (internal) │ │
│   │  relay-client    │ │  relay-client    │ │  relay-client    │ │
│   └──────┬───────┘   └──────┬───────┘   └──────┬───────┘ │
│          │                  │                  │         │
│          └──────────────────┼──────────────────┘         │
│                             │ HTTPS + HMAC 签名          │
│                             ▼                             │
│                   ┌──────────────────┐                    │
│                   │  relay-server    │ (唯一出网节点)      │
│                   │  :18080          │                    │
│                   └──────┬───────────┘                    │
│                          │ 仅此机器有公网出口              │
└──────────────────────────┼────────────────────────────────┘
                           │
           ┌───────────────┼────────────────┐
           ▼               ▼                ▼
      ┌────────┐     ┌───────────┐    ┌───────────┐
      │ OpenAI │     │ 微信支付   │    │ httpbin   │
      └────────┘     └───────────┘    └───────────┘
```

### 组件

| 模块 | 说明 |
|------|------|
| `enterprise-relay-common` | 协议常量、DTO（`RelayRequest` / `RelayResponse`）、HMAC-SHA256 签名工具 |
| `enterprise-relay-server` | 中转网关，部署在**唯一具备出口**的机器；Spring Boot 4.x 可执行 Jar |
| `enterprise-relay-client` | 内网应用依赖的 Spring Boot Starter，提供 `RelayClient` / `RelayHttp` |
| `relay-demo` | 示例内网应用，演示一行配置透明调用第三方服务 |

---

## 2. 设计要点

### 2.1 安全模型（零信任）

1. **共享密钥 + HMAC-SHA256 签名**：每个 `clientId` 对应一个独立 secret，推荐 32 字节随机串。
2. **时间窗口 + Nonce 防重放**：5 分钟窗口外的请求直接拒绝；`clientId:nonce` 在 Caffeine 缓存中去重。
3. **逻辑名路由而非裸 URL**：`RelayRequest.target` 只允许出现在 `enterprise.relay.server.targets.*` 配置里的逻辑名，从根本上消除 SSRF。
4. **请求头黑名单 / 响应头白名单**：避免把内部敏感头（Cookie、内部鉴权）透传给第三方；只把必要头回传给内网。
5. **服务端注入凭据（injected-headers）**：如 OpenAI 的 `Authorization: Bearer xxx` 在 server 端注入，内网应用永远看不到 API Key。
6. **签名采用常量时间比较**：`MessageDigest.isEqual`，避免时序侧信道。

### 2.2 可靠性

- **多 endpoint + 轮询**：client 端支持配置多个 relay-server 地址做故障切换。
- **有限重试（仅网络错误/5xx）**：默认 2 次，指数退避；业务级 4xx 不重试。
- **按 target 限流**：`resilience4j-ratelimiter`，防止个别下游把出口打满。
- **独立熔断可扩展**：`resilience4j-circuitbreaker` 已引入，可按 target 注册 `CircuitBreaker` Bean。
- **超时分层**：connect 3s / read 默认 10s，可在 target 级别覆盖。

### 2.3 可观测性

- `GET /relay/v1/health` 健康探针（不鉴权，方便 LB 检测）。
- `GET /actuator/prometheus` 导出指标，与企业框架 `enterprise-monitor` 复用。
- 每次中转生成 `traceId`，返回给 client 并写入日志；日志格式：
  `[relay] traceId=xx client=xx target=xx method=xx url=xx`

### 2.4 性能

- Server 使用 Servlet 栈 + `RestTemplate`，一次请求不解析响应体，仅透传字节，避免额外反序列化开销。
- Body 统一 Base64 编码，保证二进制安全（图片、protobuf 均可）。
- 已保留切换到 WebClient / Reactor 的扩展点（`spring-boot-starter-webflux` 已引入）。

---

## 3. 协议

### 3.1 请求头

| Header | 说明 |
|--------|------|
| `X-Relay-Client-Id` | 客户端逻辑名 |
| `X-Relay-Timestamp` | 毫秒时间戳 |
| `X-Relay-Nonce` | 随机串（UUID 即可），server 端按 `clientId:nonce` 去重 |
| `X-Relay-Signature` | HMAC-SHA256 签名（Hex 小写） |

### 3.2 签名待签串

```
clientId + "\n" +
timestamp + "\n" +
nonce + "\n" +
sha256Hex(rawJsonBody)
```

Key 为 `secret`，使用 `HmacSHA256`，输出 Hex 字符串。

### 3.3 请求体 `RelayRequest`

```json
{
  "target": "httpbin",
  "method": "POST",
  "path": "/post",
  "query":   { "k": "v" },
  "headers": { "Accept": "application/json" },
  "bodyBase64": "<base64>",
  "timeoutMs": 8000
}
```

### 3.4 响应体 `RelayResponse`

```json
{
  "status": 200,
  "headers": { "Content-Type": "application/json" },
  "bodyBase64": "<base64>",
  "relayCode": 0,
  "relayMessage": null,
  "traceId": "a1b2...",
  "costMs": 127
}
```

- `relayCode=0` 表示中转层成功；`status` 为第三方返回的 HTTP 状态。
- `relayCode!=0` 表示中转层自身异常（鉴权失败、target 未命中、限流、超时等），此时 `status=-1`。

---

## 4. 快速开始

### 4.1 部署 Relay Server（只做一次，在能访问外网的机器上）

```bash
mvn -pl enterprise-framework/enterprise-relay/enterprise-relay-server \
    -am clean package -DskipTests

export OPENAI_API_KEY=sk-xxxxxx
java -jar enterprise-framework/enterprise-relay/enterprise-relay-server/target/relay-server.jar
```

修改 `application.yml` 里的 `clients.*` 和 `targets.*` 来注册客户端和目标服务。
**secret 推荐通过环境变量或配置中心注入**，禁止提交到仓库。

### 4.2 内网应用集成 SDK

在 `pom.xml` 添加：

```xml
<dependency>
    <groupId>com.enterprise</groupId>
    <artifactId>enterprise-relay-client</artifactId>
    <version>1.0.0-SNAPSHOT</version>
</dependency>
```

在 `application.yml` 配置：

```yaml
enterprise:
  relay:
    client:
      endpoints:
        - http://relay-server-host:18080
      client-id: internal-app-a
      secret: ${RELAY_SECRET}
```

然后**直接注入使用**：

```java
@Autowired RelayHttp relayHttp;

String body = relayHttp.get("httpbin", "/get", Map.of("q", "x"), Map.of());
String resp = relayHttp.postJson("openai", "/v1/chat/completions", payload);
```

内网应用无需关心网络拓扑，不需要任何 host/IP 特殊配置。

### 4.3 验证

```bash
# demo 启动后
curl "http://localhost:8090/demo/httpbin?name=world"
```

---

## 5. 运维手册

### 5.1 新增一个第三方服务

编辑 server 端 `application.yml`：

```yaml
enterprise:
  relay:
    server:
      targets:
        my-new-vendor:
          base-url: https://api.vendor.com
          allowed-clients: [internal-app-a]
          qps: 30
          injected-headers:
            Authorization: "Bearer ${VENDOR_API_KEY}"
```

重启即可；内网应用无需改代码，只需在业务里用 `target="my-new-vendor"` 调用。

### 5.2 密钥轮换

1. 在 `application.yml` 的 `clients` 中临时**同时保留**新旧 `clientId`；
2. 下发新 secret 到对应应用；
3. 确认 24h 内老 secret 不再出现在日志；
4. 删除旧条目。

### 5.3 常见错误码

| HTTP 状态 | `relayCode` | 含义 | 处理 |
|-----------|-------------|------|------|
| 401 | 401 | 签名缺失/错误/过期/nonce 重放 | 检查时钟、密钥、是否复用 nonce |
| 403 | 403 | client 未被允许访问该 target | 修改 `targets.*.allowed-clients` |
| 404 | 404 | target 未配置 | 检查拼写或先加配置 |
| 429 | 429 | target QPS 超限 | 增加 `qps` 或降低调用方速率 |
| 502 | 502 | 上游调用异常/超时 | 查看 server 日志 traceId |

### 5.4 监控关注指标

- `http_server_requests_seconds_count{uri="/relay/v1/invoke"}` QPS
- `http_server_requests_seconds_max` 尾延迟
- `resilience4j_ratelimiter_available_permissions` 限流水位
- 自定义：按 `target` 维度统计成功率（可在 `RelayService` 里打 Micrometer tag）

---

## 6. 安全注意事项（OWASP 对齐）

- **A01 Broken Access Control**：targets 的 `allowed-clients` 强制每路由粒度鉴权。
- **A02 Crypto Failures**：HMAC-SHA256 + 常量时间比较；secret 最少 32 字节。
- **A03 Injection (SSRF)**：逻辑名路由，拒绝任意 URL；禁止客户端指定 baseUrl。
- **A05 Misconfig**：默认配置把 `Host`、内部鉴权头列入 denied；响应头白名单。
- **A07 Auth Failures**：时间戳 + Nonce 双重防重放。
- **A09 Logging**：所有拒绝请求打印原因；调用链写入 `traceId`。
- 生产务必启用 HTTPS（反向代理终结即可）；内网链路建议 mTLS。

---

## 7. 后续演进路线

- [ ] 把配置从 yaml 迁到 Nacos / Apollo，支持动态增删 target。
- [ ] 客户端改用 `HttpServiceProxyFactory`（Spring 6.1+ HTTP Interface），声明式调用。
- [ ] 在 server 侧接入 OpenTelemetry，跨 client→server→upstream 串联链路。
- [ ] Server 多副本时把 nonce 缓存迁到 Redis，避免 LB 后节点各自去重漏检。
- [ ] 大流式响应（SSE / gRPC-Web）采用 WebClient 长连接透传。
