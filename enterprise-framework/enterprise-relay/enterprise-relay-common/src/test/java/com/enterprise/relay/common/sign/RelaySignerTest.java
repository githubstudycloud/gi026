package com.enterprise.relay.common.sign;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RelaySignerTest {

    @Test
    void sign_and_verify_roundTrip() {
        String clientId = "app-a";
        long ts = 1_700_000_000_000L;
        String nonce = "abc123";
        byte[] body = "{\"target\":\"x\"}".getBytes(StandardCharsets.UTF_8);
        String secret = "top-secret";

        String sig = RelaySigner.sign(clientId, ts, nonce, body, secret);
        assertTrue(RelaySigner.verify(sig, RelaySigner.sign(clientId, ts, nonce, body, secret)));
        assertFalse(RelaySigner.verify(sig, RelaySigner.sign(clientId, ts, nonce, body, "wrong-secret")));
        assertFalse(RelaySigner.verify(sig, RelaySigner.sign(clientId, ts + 1, nonce, body, secret)));
    }

    @Test
    void empty_body_signs_ok() {
        String sig = RelaySigner.sign("c", 1L, "n", new byte[0], "s");
        assertTrue(sig.length() == 64); // sha256 hex length
    }
}
