package com.enterprise.relay.common.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.HashMap;
import java.util.Map;

/**
 * 中转响应模型。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class RelayResponse {

    /** 第三方返回的 HTTP 状态码；-1 表示中转层本身异常。 */
    private int status;

    /** 响应头。 */
    @Builder.Default
    private Map<String, String> headers = new HashMap<>();

    /** 响应体（Base64 编码）。 */
    private String bodyBase64;

    /** 中转层错误码：0 成功；非 0 为 relay 层故障（如路由未命中、限流、超时）。 */
    @Builder.Default
    private int relayCode = 0;

    /** 中转层错误描述。 */
    private String relayMessage;

    /** 追踪 ID。 */
    private String traceId;

    /** 服务端耗时，毫秒。 */
    private long costMs;
}
