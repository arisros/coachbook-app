package com.coachbook.mockpay.webhook;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class SignatureTest {

    @Test
    void testMatchesOpenssl() {
        // printf '%s' '1765778400.{"eventId":"evt_1"}' | openssl dgst -sha256 -hmac
        // 'test-webhook-secret-at-least-32-bytes'
        assertEquals(
                "0e61579613b2306b02533f5a4e4f2075ed6efd1f7845eb4839e6b4bb1e4ec7c1",
                Signature.sign("test-webhook-secret-at-least-32-bytes", 1765778400L, "{\"eventId\":\"evt_1\"}"));
    }
}
