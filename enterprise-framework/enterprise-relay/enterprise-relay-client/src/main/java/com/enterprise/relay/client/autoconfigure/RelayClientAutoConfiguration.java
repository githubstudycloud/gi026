package com.enterprise.relay.client.autoconfigure;

import com.enterprise.relay.client.RelayClient;
import com.enterprise.relay.client.RelayHttp;
import com.enterprise.relay.client.config.RelayClientProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;

/**
 * Relay Client 自动装配。
 */
@Configuration
@EnableConfigurationProperties(RelayClientProperties.class)
@ConditionalOnProperty(prefix = "enterprise.relay.client", name = "enabled", havingValue = "true", matchIfMissing = true)
public class RelayClientAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean(name = "relayRestTemplate")
    public RestTemplate relayRestTemplate(RelayClientProperties props) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(props.getConnectTimeoutMs()));
        factory.setReadTimeout(Duration.ofMillis(props.getReadTimeoutMs()));
        return new RestTemplateBuilder()
                .requestFactory(() -> factory)
                .build();
    }

    @Bean
    @ConditionalOnMissingBean
    public ObjectMapper relayObjectMapper() {
        return new ObjectMapper();
    }

    @Bean
    @ConditionalOnMissingBean
    public RelayClient relayClient(RelayClientProperties props,
                                   RestTemplate relayRestTemplate,
                                   ObjectMapper relayObjectMapper) {
        return new RelayClient(props, relayRestTemplate, relayObjectMapper);
    }

    @Bean
    @ConditionalOnMissingBean
    public RelayHttp relayHttp(RelayClient relayClient) {
        return new RelayHttp(relayClient);
    }
}
