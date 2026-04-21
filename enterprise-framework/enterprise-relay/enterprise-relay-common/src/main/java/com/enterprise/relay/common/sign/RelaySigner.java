package com.enterprise.relay.common.sign;

import com.enterprise.relay.common.constant.RelayConstants;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

/**
 * HMAC-SHA256 签名工具。
 *
 * <p>待签名串格式（LF 拼接）：</p>
 * <pre>
 *   clientId\n
 *   timestamp\n
 *   nonce\n
 *   sha256Hex(rawBody)
 * </pre>
 *
 * <p>Server 与 Client 必须使用同一 secret；secret 建议通过配置中心下发，禁止入库。</p>
 */
public final class RelaySigner {

    private RelaySigner() {
    }

    /**
     * 生成签名。
     *
     * @param clientId  客户端 ID
     * @param timestamp 请求毫秒时间戳
     * @param nonce     随机串
     * @param rawBody   原始请求体字节（JSON 序列化后的 {@code RelayRequest}）
     * @param secret    共享密钥
     * @return Hex 编码的签名
     */
    public static String sign(String clientId, long timestamp, String nonce, byte[] rawBody, String secret) {
        String toSign = clientId + "\n" + timestamp + "\n" + nonce + "\n" + sha256Hex(rawBody);
        try {
            Mac mac = Mac.getInstance(RelayConstants.SIGN_ALGORITHM);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), RelayConstants.SIGN_ALGORITHM));
            return HexFormat.of().formatHex(mac.doFinal(toSign.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("Relay signature generation failed", e);
        }
    }

    /**
     * 常量时间比较，防时序侧信道攻击。
     */
    public static boolean verify(String expected, String actual) {
        if (expected == null || actual == null) {
            return false;
        }
        byte[] a = expected.getBytes(StandardCharsets.UTF_8);
        byte[] b = actual.getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(a, b);
    }

    private static String sha256Hex(byte[] bytes) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(bytes == null ? new byte[0] : bytes));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
