package com.enterprise.relay.client;

import com.enterprise.relay.common.constant.RelayConstants;
import com.enterprise.relay.common.dto.RelayRequest;
import com.enterprise.relay.common.dto.RelayResponse;
import com.enterprise.relay.common.sign.RelaySigner;
import com.enterprise.relay.client.config.RelayClientProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 面向内网应用的 Relay 调用客户端。
 *
 * <p>职责：</p>
 * <ul>
 *   <li>序列化 {@link RelayRequest}、计算签名、添加安全头</li>
 *   <li>在多个 Relay Server 之间做轮询 + 故障切换</li>
 *   <li>对网络错误和 5xx 做有限次重试</li>
 * </ul>
 */
@Slf4j
@RequiredArgsConstructor
public class RelayClient {

    private final RelayClientProperties properties;
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;
    private final AtomicInteger roundRobin = new AtomicInteger(0);

    /**
     * 同步调用第三方服务。
     *
     * @param request 中转请求
     * @return 中转响应
     */
    public RelayResponse invoke(RelayRequest request) {
        byte[] body;
        try {
            body = objectMapper.writeValueAsBytes(request);
        } catch (Exception e) {
            throw new IllegalArgumentException("serialize RelayRequest failed", e);
        }

        Throwable last = null;
        int attempts = Math.max(1, properties.getMaxRetry() + 1);
        int endpointCount = properties.getEndpoints().size();
        if (endpointCount == 0) {
            throw new IllegalStateException("no relay endpoints configured");
        }

        for (int i = 0; i < attempts; i++) {
            String endpoint = properties.getEndpoints()
                    .get(Math.floorMod(roundRobin.getAndIncrement(), endpointCount));
            try {
                return doPost(endpoint, body);
            } catch (ResourceAccessException | RelayServerException e) {
                last = e;
                log.warn("[relay-client] attempt {}/{} failed endpoint={} err={}",
                        i + 1, attempts, endpoint, e.getMessage());
                sleepQuietly(properties.getRetryBackoffMs() * (1L << i));
            }
        }
        throw new IllegalStateException("relay invoke exhausted retries", last);
    }

    private RelayResponse doPost(String endpoint, byte[] body) {
        long ts = System.currentTimeMillis();
        String nonce = UUID.randomUUID().toString().replace("-", "");
        String sig = RelaySigner.sign(properties.getClientId(), ts, nonce, body, properties.getSecret());

        HttpHeaders headers = new HttpHeaders();
        headers.set("Content-Type", "application/json");
        headers.set(RelayConstants.HEADER_CLIENT_ID, properties.getClientId());
        headers.set(RelayConstants.HEADER_TIMESTAMP, String.valueOf(ts));
        headers.set(RelayConstants.HEADER_NONCE, nonce);
        headers.set(RelayConstants.HEADER_SIGNATURE, sig);

        HttpEntity<byte[]> entity = new HttpEntity<>(body, headers);
        String url = stripTrailingSlash(endpoint) + RelayConstants.RELAY_ENDPOINT;

        ResponseEntity<RelayResponse> resp = restTemplate.exchange(
                url, HttpMethod.POST, entity, RelayResponse.class);
        if (!resp.getStatusCode().is2xxSuccessful() || resp.getBody() == null) {
            throw new RelayServerException("relay server returned " + resp.getStatusCode());
        }
        return resp.getBody();
    }

    private static String stripTrailingSlash(String s) {
        return s.endsWith("/") ? s.substring(0, s.length() - 1) : s;
    }

    private static void sleepQuietly(long ms) {
        try {
            Thread.sleep(Math.max(0, ms));
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
        }
    }

    /** Relay Server 侧协议级错误。 */
    public static class RelayServerException extends RuntimeException {
        public RelayServerException(String msg) {
            super(msg);
        }
    }
}
