package com.coachbook.backend.transaction.payment;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class WebhookVerifierTest {

    static final String SECRET = "test-webhook-secret-at-least-32-bytes";
    private static final long NOW = 1765778400L;
    private static final String BODY = "{\"eventId\":\"evt_1\"}";

    @Spy
    private PaymentProperties properties = new PaymentProperties(
            "http://mockpay",
            "test-server-key-16+",
            "http://cb",
            null,
            SECRET,
            Duration.ofMinutes(15),
            Duration.ofMinutes(5));

    @Spy
    private Clock clock = Clock.fixed(Instant.ofEpochSecond(NOW), ZoneId.of("Asia/Jakarta"));

    @InjectMocks
    private WebhookVerifier verifier;

    @Test
    void testSameSignatureAsMockpayAndOpenssl() {
        assertEquals(
                "0e61579613b2306b02533f5a4e4f2075ed6efd1f7845eb4839e6b4bb1e4ec7c1",
                WebhookVerifier.sign(SECRET, NOW, BODY));
    }

    @Test
    void testValidWebhookPasses() {
        assertDoesNotThrow(() -> verifier.verify(Long.toString(NOW), WebhookVerifier.sign(SECRET, NOW, BODY), BODY));
    }

    @Test
    void testChangedBodyFails() {
        String signature = WebhookVerifier.sign(SECRET, NOW, BODY);

        WebhookException e = assertThrows(
                WebhookException.class,
                () -> verifier.verify(Long.toString(NOW), signature, "{\"eventId\":\"evt_2\"}"));

        assertEquals("Invalid webhook signature", e.getMessage());
    }

    @Test
    void testOldWebhookFailsEvenWithAValidSignature() {
        long sixMinutesAgo = NOW - 360;

        WebhookException e = assertThrows(
                WebhookException.class,
                () -> verifier.verify(
                        Long.toString(sixMinutesAgo), WebhookVerifier.sign(SECRET, sixMinutesAgo, BODY), BODY));

        assertEquals("Webhook timestamp is too old or in the future", e.getMessage());
    }

    @Test
    void testMissingHeadersFail() {
        assertThrows(WebhookException.class, () -> verifier.verify(null, null, BODY));
        assertThrows(WebhookException.class, () -> verifier.verify("yesterday", "abc", BODY));
    }
}
