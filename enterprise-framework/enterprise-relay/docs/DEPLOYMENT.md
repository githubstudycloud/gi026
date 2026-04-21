# Relay 模块部署指南

## 拓扑

| 角色 | 机器 | 端口 | 备注 |
|------|------|------|------|
| relay-server | 唯一能访问公网/第三方的机器（以下称 **edge-node**） | 18080 | 建议仅绑定内网网卡 |
| relay-client | 其他所有内网应用服务器 | — | 以依赖方式引入 |

## 步骤 1：在 edge-node 部署 relay-server

```bash
# 1. 构建
cd /opt
git clone <repo-url> enterprise-framework
cd enterprise-framework
mvn -pl enterprise-framework/enterprise-relay/enterprise-relay-server -am clean package -DskipTests

# 2. 准备配置
cp enterprise-framework/enterprise-relay/enterprise-relay-server/src/main/resources/application.yml /etc/relay/application.yml
# 编辑 /etc/relay/application.yml：
#   - clients.<id>: <32字节随机>
#   - targets.<name>.base-url / allowed-clients / injected-headers

# 3. 启动（systemd 示例见下方）
OPENAI_API_KEY=sk-xxx java -jar enterprise-framework/enterprise-relay/enterprise-relay-server/target/relay-server.jar \
    --spring.config.location=/etc/relay/application.yml
```

### systemd 单元文件（/etc/systemd/system/relay-server.service）

```ini
[Unit]
Description=Enterprise Relay Server
After=network.target

[Service]
Type=simple
User=relay
WorkingDirectory=/opt/relay
EnvironmentFile=/etc/relay/env   # 放 secret / OPENAI_API_KEY 等
ExecStart=/usr/bin/java -Xms512m -Xmx1g -jar /opt/relay/relay-server.jar \
          --spring.config.location=/etc/relay/application.yml
Restart=always
RestartSec=5
LimitNOFILE=65535

[Install]
WantedBy=multi-user.target
```

`/etc/relay/env` 权限应为 `600`，所有者 `relay`：

```
OPENAI_API_KEY=sk-xxxxx
VENDOR_API_KEY=...
```

## 步骤 2：网络策略

| 来源 | 目的 | 端口 | 说明 |
|------|------|------|------|
| 内网所有 app 节点 | edge-node | 18080 | 仅允许内网 CIDR |
| edge-node | 公网 | 443 | 建议只放行白名单 FQDN |
| 其他 app 节点 | 公网 | — | **禁止**，强制走 relay |

防火墙（iptables 示例）：

```bash
# app 节点禁止直出公网 443（保留 DNS 和内部）
iptables -A OUTPUT -d 10.0.0.0/8 -j ACCEPT
iptables -A OUTPUT -p tcp --dport 443 -j REJECT
```

## 步骤 3：客户端应用接入

参考 [README.md §4.2](../README.md)。

## 步骤 4：灰度

1. 在一个 app 节点加 `enterprise-relay-client` 依赖，将原第三方调用改为 `relayHttp.*`；
2. 观察 `relay-server` 日志和 `/actuator/prometheus` 指标；
3. 逐步扩大到全量，最后收紧防火墙。

## 回滚

- 客户端：移除 SDK 依赖或把 `enterprise.relay.client.enabled=false`，恢复直连；
- 服务端：下线 systemd unit；因为协议独立，不会影响其他业务。

## 健康检查

```bash
curl http://edge-node:18080/relay/v1/health
# {"status":"UP","ts":...}
```

LB 探针建议用该接口，而不是 `/actuator/health`（后者鉴权可能开启）。

## 高可用（可选）

目前设计为**单点出口**（因为只有一台机器有出网权限）。如果未来能开放第二台机器出网，推荐：

1. 在两台 edge-node 上各部署一份 relay-server；
2. client 的 `endpoints` 列出两个地址，自动轮询 + 故障切换；
3. Nonce 缓存改用 Redis（`spring.data.redis.*`），避免节点间互不感知导致的重放窗口漏洞。
