package com.enterprise.relay.server.service;

import com.enterprise.relay.common.dto.RelayRequest;
import com.enterprise.relay.common.dto.RelayResponse;
import com.enterprise.relay.server.config.RelayServerProperties;
import com.enterprise.relay.server.config.RelayServerProperties.Target;
import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import io.github.resilience4j.ratelimiter.RateLimiterRegistry;
import io.github.resilience4j.ratelimiter.RequestNotPermitted;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * 中转核心服务：解析 {@link RelayRequest}、执行真正的上游 HTTP 调用。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RelayService {

    private final RelayServerProperties properties;
    private final RestTemplate upstreamRestTemplate;
    private final RateLimiterRegistry rateLimiterRegistry = RateLimiterRegistry.ofDefaults();

    public RelayResponse relay(String clientId, RelayRequest request) {
        long start = System.currentTimeMillis();
        String traceId = UUID.randomUUID().toString().replace("-", "");

        Target target = properties.getTargets().get(request.getTarget());
        if (target == null) {
            return relayFail(traceId, start, 404, "unknown target: " + request.getTarget());
        }
        if (!target.getAllowedClients().isEmpty() && !target.getAllowedClients().contains(clientId)) {
            return relayFail(traceId, start, 403, "client not allowed for target");
        }

        // 按 target 做限流
        if (target.getQps() > 0) {
            RateLimiter rl = rateLimiterRegistry.rateLimiter("target:" + request.getTarget(),
                    RateLimiterConfig.custom()
                            .limitRefreshPeriod(Duration.ofSeconds(1))
                            .limitForPeriod(target.getQps())
                            .timeoutDuration(Duration.ZERO)
                            .build());
            try {
                RateLimiter.decorateRunnable(rl, () -> { }).run();
            } catch (RequestNotPermitted e) {
                return relayFail(traceId, start, 429, "target rate limit exceeded");
            }
        }

        try {
            return doInvoke(clientId, request, target, traceId, start);
        } catch (RestClientResponseException e) {
            // 上游返回了非 2xx，属于正常透传
            RelayResponse resp = new RelayResponse();
            resp.setStatus(e.getStatusCode().value());
            resp.setBodyBase64(Base64.getEncoder().encodeToString(e.getResponseBodyAsByteArray()));
            resp.setTraceId(traceId);
            resp.setCostMs(System.currentTimeMillis() - start);
            return resp;
        } catch (Exception e) {
            log.error("relay invoke failed traceId={} target={}", traceId, request.getTarget(), e);
            return relayFail(traceId, start, 502, "upstream invoke failed: " + e.getMessage());
        }
    }

    private RelayResponse doInvoke(String clientId, RelayRequest req, Target target, String traceId, long start) {
        // 1. 构造 URL
        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(target.getBaseUrl())
                .path(req.getPath() == null ? "" : req.getPath());
        if (req.getQuery() != null) {
            req.getQuery().forEach(builder::queryParam);
        }
        String url = builder.build(true).toUriString();

        // 2. 组装请求头
        HttpHeaders headers = new HttpHeaders();
        if (req.getHeaders() != null) {
            req.getHeaders().forEach((k, v) -> {
                if (!isDenied(k)) {
                    headers.add(k, v);
                }
            });
        }
        // server 侧注入的头（如凭据），覆盖 client 传入的同名头
        target.getInjectedHeaders().forEach(headers::set);

        // 3. 构造 body
        byte[] body = req.getBodyBase64() == null
                ? new byte[0]
                : Base64.getDecoder().decode(req.getBodyBase64());

        HttpMethod method = HttpMethod.valueOf(req.getMethod().toUpperCase(Locale.ROOT));
        HttpEntity<byte[]> entity = new HttpEntity<>(body, headers);

        log.info("[relay] traceId={} client={} target={} method={} url={}",
                traceId, clientId, req.getTarget(), method, url);

        ResponseEntity<byte[]> upstream = upstreamRestTemplate.exchange(url, method, entity, byte[].class);

        // 4. 过滤响应头
        MultiValueMap<String, String> respHeaders = filterResponseHeaders(upstream.getHeaders());

        RelayResponse resp = new RelayResponse();
        resp.setStatus(upstream.getStatusCode().value());
        respHeaders.forEach((k, v) -> resp.getHeaders().put(k, String.join(",", v)));
        byte[] respBody = upstream.getBody();
        resp.setBodyBase64(respBody == null ? null : Base64.getEncoder().encodeToString(respBody));
        resp.setTraceId(traceId);
        resp.setCostMs(System.currentTimeMillis() - start);
        return resp;
    }

    private boolean isDenied(String headerName) {
        String lower = headerName.toLowerCase(Locale.ROOT);
        for (String denied : properties.getDeniedRequestHeaders()) {
            if (lower.equals(denied.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    private MultiValueMap<String, String> filterResponseHeaders(HttpHeaders src) {
        MultiValueMap<String, String> result = new LinkedMultiValueMap<>();
        List<String> allow = properties.getAllowedResponseHeaders();
        for (Map.Entry<String, List<String>> e : src.entrySet()) {
            String lower = e.getKey().toLowerCase(Locale.ROOT);
            for (String a : allow) {
                if (lower.equals(a.toLowerCase(Locale.ROOT))) {
                    result.addAll(e.getKey(), e.getValue());
                    break;
                }
            }
        }
        return result;
    }

    private RelayResponse relayFail(String traceId, long start, int code, String msg) {
        RelayResponse r = new RelayResponse();
        r.setStatus(-1);
        r.setRelayCode(code);
        r.setRelayMessage(msg);
        r.setTraceId(traceId);
        r.setCostMs(System.currentTimeMillis() - start);
        return r;
    }
}
