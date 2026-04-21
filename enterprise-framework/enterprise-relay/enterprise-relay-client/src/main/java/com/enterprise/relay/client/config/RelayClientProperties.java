package com.enterprise.relay.client.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.util.List;

/**
 * Relay Client 配置。
 */
@Data
@Validated
@ConfigurationProperties(prefix = "enterprise.relay.client")
public class RelayClientProperties {

    /** 是否启用客户端自动装配。 */
    private boolean enabled = true;

    /** Relay Server 地址列表，支持多台做故障切换。 */
    @NotNull
    private List<String> endpoints = List.of();

    /** 本服务在 Relay Server 上注册的 clientId。 */
    @NotBlank
    private String clientId = "";

    /** 与 Server 共享的密钥，推荐通过配置中心/环境变量注入。 */
    @NotBlank
    private String secret = "";

    /** 连接超时毫秒。 */
    private int connectTimeoutMs = 3_000;

    /** 读超时毫秒。 */
    private int readTimeoutMs = 15_000;

    /** 重试次数（只对网络/5xx 错误重试）。 */
    private int maxRetry = 2;

    /** 重试间隔毫秒。 */
    private long retryBackoffMs = 500L;
}
