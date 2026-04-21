package com.enterprise.relay.client;

import com.enterprise.relay.common.dto.RelayRequest;
import com.enterprise.relay.common.dto.RelayResponse;
import lombok.RequiredArgsConstructor;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

/**
 * 在 {@link RelayClient} 之上封装的高层便捷 API，模拟常见 HTTP 客户端用法。
 *
 * <pre>
 * RelayHttp http = new RelayHttp(relayClient);
 * String json = http.get("openai", "/v1/models");
 * String resp = http.postJson("wechat-pay", "/v3/pay/transactions/jsapi", jsonBody);
 * </pre>
 */
@RequiredArgsConstructor
public class RelayHttp {

    private final RelayClient client;

    public String get(String target, String path) {
        return get(target, path, Map.of(), Map.of());
    }

    public String get(String target, String path, Map<String, String> query, Map<String, String> headers) {
        RelayRequest req = RelayRequest.builder()
                .target(target).method("GET").path(path)
                .query(new HashMap<>(query))
                .headers(new HashMap<>(headers))
                .build();
        return extractBody(client.invoke(req));
    }

    public String postJson(String target, String path, String json) {
        return postJson(target, path, json, Map.of());
    }

    public String postJson(String target, String path, String json, Map<String, String> headers) {
        Map<String, String> h = new HashMap<>(headers);
        h.putIfAbsent("Content-Type", "application/json");
        RelayRequest req = RelayRequest.builder()
                .target(target).method("POST").path(path)
                .headers(h)
                .bodyBase64(Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8)))
                .build();
        return extractBody(client.invoke(req));
    }

    private String extractBody(RelayResponse resp) {
        if (resp.getRelayCode() != 0) {
            throw new IllegalStateException("relay failed: " + resp.getRelayCode() + " " + resp.getRelayMessage());
        }
        if (resp.getStatus() >= 400) {
            throw new IllegalStateException("upstream http " + resp.getStatus() + ": " + decode(resp));
        }
        return decode(resp);
    }

    private String decode(RelayResponse resp) {
        if (resp.getBodyBase64() == null) {
            return "";
        }
        return new String(Base64.getDecoder().decode(resp.getBodyBase64()), StandardCharsets.UTF_8);
    }
}
