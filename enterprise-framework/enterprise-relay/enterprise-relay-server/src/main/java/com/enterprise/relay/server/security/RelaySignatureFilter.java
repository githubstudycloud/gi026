package com.enterprise.relay.server.security;

import com.enterprise.relay.common.constant.RelayConstants;
import com.enterprise.relay.common.sign.RelaySigner;
import com.enterprise.relay.server.config.RelayServerProperties;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingRequestWrapper;

import java.io.IOException;
import java.time.Duration;

/**
 * 签名 + 时间戳 + 防重放 的请求鉴权过滤器。
 *
 * <p>拦截 {@code /relay/**} 路径。健康检查放行。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RelaySignatureFilter extends OncePerRequestFilter {

    private final RelayServerProperties properties;

    /**
     * nonce 去重缓存：5 分钟过期即可，与签名时间窗口对齐。
     */
    private final Cache<String, Boolean> nonceCache = Caffeine.newBuilder()
            .expireAfterWrite(Duration.ofMillis(RelayConstants.TIMESTAMP_WINDOW_MS))
            .maximumSize(200_000)
            .build();

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String uri = request.getRequestURI();
        return !uri.startsWith("/relay/") || uri.equals(RelayConstants.HEALTH_ENDPOINT);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        ContentCachingRequestWrapper wrapped = new ContentCachingRequestWrapper(request);
        // 触发读取以便缓存 body
        wrapped.getInputStream().readAllBytes();
        byte[] body = wrapped.getContentAsByteArray();

        String clientId = wrapped.getHeader(RelayConstants.HEADER_CLIENT_ID);
        String timestampStr = wrapped.getHeader(RelayConstants.HEADER_TIMESTAMP);
        String nonce = wrapped.getHeader(RelayConstants.HEADER_NONCE);
        String signature = wrapped.getHeader(RelayConstants.HEADER_SIGNATURE);

        if (clientId == null || timestampStr == null || nonce == null || signature == null) {
            reject(response, 401, "missing signature headers");
            return;
        }

        String secret = properties.getClients().get(clientId);
        if (secret == null) {
            reject(response, 401, "unknown client: " + clientId);
            return;
        }

        long timestamp;
        try {
            timestamp = Long.parseLong(timestampStr);
        } catch (NumberFormatException e) {
            reject(response, 401, "invalid timestamp");
            return;
        }
        if (Math.abs(System.currentTimeMillis() - timestamp) > RelayConstants.TIMESTAMP_WINDOW_MS) {
            reject(response, 401, "timestamp out of window");
            return;
        }

        String expected = RelaySigner.sign(clientId, timestamp, nonce, body, secret);
        if (!RelaySigner.verify(expected, signature)) {
            reject(response, 401, "signature mismatch");
            return;
        }

        // 防重放：nonce 在窗口内只允许出现一次
        String key = clientId + ":" + nonce;
        if (nonceCache.getIfPresent(key) != null) {
            reject(response, 401, "nonce replay detected");
            return;
        }
        nonceCache.put(key, Boolean.TRUE);

        // 通过鉴权，向下传递已缓存 body 的 wrapper
        wrapped.setAttribute("relay.clientId", clientId);
        chain.doFilter(wrapped, response);
    }

    private void reject(HttpServletResponse response, int status, String message) throws IOException {
        log.warn("relay auth rejected: status={} reason={}", status, message);
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"relayCode\":" + status + ",\"relayMessage\":\"" + message + "\"}");
    }
}
