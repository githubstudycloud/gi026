package com.enterprise.relay.server.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;

/**
 * Relay Server 自动装配。
 */
@Configuration
@EnableConfigurationProperties(RelayServerProperties.class)
public class RelayServerAutoConfiguration {

    /**
     * 上游调用使用的 RestTemplate。
     *
     * <p>选择 RestTemplate 而非 WebClient 是为了让示例更直观；在高并发场景下
     * 可替换为 WebClient，配置与 DTO 完全兼容。</p>
     */
    @Bean
    public RestTemplate upstreamRestTemplate(RelayServerProperties props) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(3_000));
        factory.setReadTimeout(Duration.ofMillis(props.getDefaultTimeoutMs()));
        return new RestTemplateBuilder()
                .requestFactory(() -> factory)
                .build();
    }
}
