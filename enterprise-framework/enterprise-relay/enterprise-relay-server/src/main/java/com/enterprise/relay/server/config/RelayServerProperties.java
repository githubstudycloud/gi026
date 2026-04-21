package com.enterprise.relay.server.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Relay Server 配置属性。
 */
@Data
@Validated
@ConfigurationProperties(prefix = "enterprise.relay.server")
public class RelayServerProperties {

    /** 是否启用。 */
    private boolean enabled = true;

    /** 默认超时（毫秒）。 */
    private int defaultTimeoutMs = 10_000;

    /** 最大请求体大小（字节）。 */
    private long maxBodyBytes = 10 * 1024 * 1024L;

    /** 全局 QPS 限流（0 表示关闭）。 */
    private int globalQps = 500;

    /** 单客户端 QPS。 */
    private int perClientQps = 100;

    /** 响应头白名单（按前缀或精确匹配）。 */
    private List<String> allowedResponseHeaders = List.of(
            "content-type", "content-encoding", "content-length", "etag", "last-modified", "cache-control");

    /** 请求头黑名单：永不从 client 透传到第三方。 */
    private List<String> deniedRequestHeaders = List.of(
            "host", "authorization-internal", "cookie-internal");

    /** 客户端凭证表：clientId -> secret。 */
    private Map<String, @NotBlank String> clients = Collections.emptyMap();

    /** 目标服务路由表：逻辑名 -> 上游配置。 */
    private Map<String, @Valid Target> targets = Collections.emptyMap();

    /**
     * 目标第三方服务配置。
     */
    @Data
    public static class Target {

        /** 基础 URL，必须 https（内网非敏感场景可放宽）。 */
        @NotBlank
        private String baseUrl;

        /** 允许该 target 的客户端 ID 列表；为空表示所有已认证客户端均可访问。 */
        private List<String> allowedClients = List.of();

        /** 单 target 的 QPS 限流，0 表示不限。 */
        private int qps = 0;

        /** 该 target 的默认超时。 */
        private Integer timeoutMs;

        /** 固定附加请求头（例如第三方 API Key，不应让 client 知道）。 */
        private Map<String, String> injectedHeaders = Collections.emptyMap();
    }
}
