package com.enterprise.relay.server.controller;

import com.enterprise.relay.common.constant.RelayConstants;
import com.enterprise.relay.common.dto.RelayRequest;
import com.enterprise.relay.common.dto.RelayResponse;
import com.enterprise.relay.server.service.RelayService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 中转入口。
 */
@RestController
@RequiredArgsConstructor
public class RelayController {

    private final RelayService relayService;

    @PostMapping(RelayConstants.RELAY_ENDPOINT)
    public RelayResponse invoke(@Valid @RequestBody RelayRequest request, HttpServletRequest httpRequest) {
        String clientId = (String) httpRequest.getAttribute("relay.clientId");
        return relayService.relay(clientId, request);
    }

    @GetMapping(RelayConstants.HEALTH_ENDPOINT)
    public Map<String, Object> health() {
        return Map.of("status", "UP", "ts", System.currentTimeMillis());
    }
}
