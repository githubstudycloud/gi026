# Relay 架构决策记录

## ADR-001 为什么使用"逻辑名路由"而不是"客户端指定 URL"

**状态**：Accepted

**背景**：相对简单的做法是让内网客户端把目标 URL 直接塞进请求里，服务端原样转发。

**决策**：客户端只能指定 `target` 逻辑名（如 `openai`），真正的 `baseUrl` 由服务端配置决定。

**后果**：
- ✅ 杜绝 SSRF（攻击者即使拿到 client secret 也无法让网关访问内网/任意地址）
- ✅ 第三方 API Key 等凭据可集中在 server 注入，客户端看不到
- ✅ 第三方变更 URL、加版本号时只需改 server 配置
- ❌ 新增第三方要改 server 配置，失去"零配置"的便利（但与审计合规一致）

---

## ADR-002 为什么自建协议而非使用 HTTP Forward Proxy（CONNECT/Squid）

**状态**：Accepted

**背景**：最直觉的方案是让 relay-server 做透明 HTTP 代理（Squid/Nginx forward proxy），客户端走系统代理。

**决策**：自建签名 RPC 协议。

**后果**：
- ✅ 细粒度 ACL：可按 target 授权到特定 client；不是"只要进了代理就啥都能访问"
- ✅ 集中注入第三方凭据：应用不再持有 API Key
- ✅ 可观测：每次调用都有结构化日志、traceId、指标
- ✅ 与企业框架统一鉴权栈（签名、限流、熔断）
- ❌ 客户端必须用 SDK（但本来就在 Spring 生态内）
- ❌ 对流式响应支持需要额外改造（见 README 演进路线）

---

## ADR-003 签名算法：HMAC-SHA256 + 时间窗 + Nonce

**状态**：Accepted

- HMAC-SHA256：工业标准，性能足够（单核 百万 QPS 级别）。
- 时间窗口 5 分钟：容忍机器时钟偏差，又限制重放窗口。
- Nonce 缓存使用 Caffeine（本地 LRU），window 内去重；多副本场景建议迁 Redis。
- 不使用 RSA/ECDSA 签名，因为出口机器与内网机器都在同一信任域内，对称足够且性能更好。
