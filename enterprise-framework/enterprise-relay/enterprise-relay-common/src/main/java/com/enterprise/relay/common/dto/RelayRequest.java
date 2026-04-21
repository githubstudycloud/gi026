package com.enterprise.relay.common.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.NotBlank;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.util.HashMap;
import java.util.Map;

/**
 * 中转请求模型。
 *
 * <p>Client 将对第三方的 HTTP 请求封装成该结构，由 Server 解析并真实发起对外调用。</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class RelayRequest {

    /**
     * 目标服务逻辑名（在服务端的路由表里配置），例如 {@code openai}、{@code wechat-pay}。
     * 使用逻辑名而非裸 URL 以避免 SSRF。
     */
    @NotBlank
    private String target;

    /** HTTP 方法：GET/POST/PUT/DELETE/PATCH。 */
    @NotBlank
    private String method;

    /** 相对路径。将拼接到 target 对应的 baseUrl 之后。 */
    @NotBlank
    private String path;

    /** 查询参数。 */
    @Builder.Default
    private Map<String, String> query = new HashMap<>();

    /** 透传请求头（敏感头会在 server 端按白名单过滤）。 */
    @Builder.Default
    private Map<String, String> headers = new HashMap<>();

    /** 请求体 Base64 编码，保证二进制透传安全。 */
    private String bodyBase64;

    /** 单次请求超时，毫秒。为 null 时使用服务端默认。 */
    private Integer timeoutMs;
}
