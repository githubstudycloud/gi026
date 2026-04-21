package com.enterprise.relay.common.constant;

/**
 * 中转协议常量。
 *
 * <p>定义 Relay Server 与 Relay Client 之间的协议字段。</p>
 */
public final class RelayConstants {

    private RelayConstants() {
    }

    /** 中转调用统一入口路径。 */
    public static final String RELAY_ENDPOINT = "/relay/v1/invoke";

    /** 健康检查路径。 */
    public static final String HEALTH_ENDPOINT = "/relay/v1/health";

    /** 签名头：客户端标识。 */
    public static final String HEADER_CLIENT_ID = "X-Relay-Client-Id";

    /** 签名头：时间戳（毫秒）。 */
    public static final String HEADER_TIMESTAMP = "X-Relay-Timestamp";

    /** 签名头：一次性随机串，防重放。 */
    public static final String HEADER_NONCE = "X-Relay-Nonce";

    /** 签名头：HMAC-SHA256 签名值（Hex）。 */
    public static final String HEADER_SIGNATURE = "X-Relay-Signature";

    /** TraceId 透传头。 */
    public static final String HEADER_TRACE_ID = "X-Trace-Id";

    /** 默认签名算法。 */
    public static final String SIGN_ALGORITHM = "HmacSHA256";

    /** 时间戳有效窗口（毫秒），超过则判定为重放。 */
    public static final long TIMESTAMP_WINDOW_MS = 5 * 60 * 1000L;
}
