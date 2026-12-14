package com.coachbook.mockpay.charge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.coachbook.mockpay.MockpayProperties;
import com.coachbook.mockpay.webhook.WebhookSender;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ChargeServiceTest {

    private static final ZoneId JAKARTA = ZoneId.of("Asia/Jakarta");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 15, 10, 0);

    private WebhookSender webhookSender;
    private ChargeService chargeService;

    @BeforeEach
    void setUp() {
        webhookSender = mock(WebhookSender.class);
        MockpayProperties properties = new MockpayProperties(
                "test-server-key-16+", "test-webhook-secret-at-least-32-bytes", "http://pay.test", List.of(), true);
        Clock clock = Clock.fixed(NOW.atZone(JAKARTA).toInstant(), JAKARTA);
        chargeService = new ChargeService(properties, webhookSender, clock);
    }

    @Test
    void testCreateGivesCheckoutUrl() {
        Charge charge = chargeService.create(request(NOW.plusMinutes(15)), "PAY-1");

        assertTrue(charge.getProviderRef().startsWith("mp_"));
        assertEquals("http://pay.test/checkout/" + charge.getProviderRef(), charge.getCheckoutUrl());
        assertEquals(ChargeStatus.PENDING, charge.getStatus());
        assertEquals("QRIS", charge.getMethod());
    }

    @Test
    void testSameIdempotencyKeyGivesTheSameCharge() {
        Charge first = chargeService.create(request(NOW.plusMinutes(15)), "PAY-1");
        Charge retry = chargeService.create(request(NOW.plusMinutes(15)), "PAY-1");

        assertSame(first, retry);
        assertEquals(1, chargeService.recent().size());
    }

    @Test
    void testIdempotencyKeyIsRequired() {
        ChargeException e = assertThrows(ChargeException.class, () -> chargeService.create(request(NOW), " "));
        assertEquals("Header Idempotency-Key is required", e.getMessage());
    }

    @Test
    void testPayRecordsAnEventAndSendsTheWebhook() {
        Charge charge = chargeService.create(request(NOW.plusMinutes(15)), "PAY-1");

        chargeService.pay(charge.getProviderRef());

        assertEquals(ChargeStatus.PAID, charge.getStatus());
        assertEquals(NOW, charge.getPaidAt());
        assertTrue(charge.getLastEventId().startsWith("evt_"));
        verify(webhookSender).send(charge);
    }

    @Test
    void testFailHasNoPaidAt() {
        Charge charge = chargeService.create(request(NOW.plusMinutes(15)), "PAY-1");

        chargeService.fail(charge.getProviderRef());

        assertEquals(ChargeStatus.FAILED, charge.getStatus());
        assertNull(charge.getPaidAt());
        assertNotNull(charge.getLastEventId());
    }

    @Test
    void testCannotPayTwice() {
        Charge charge = chargeService.create(request(NOW.plusMinutes(15)), "PAY-1");
        chargeService.pay(charge.getProviderRef());

        ChargeException e = assertThrows(ChargeException.class, () -> chargeService.pay(charge.getProviderRef()));

        assertEquals("Charge " + charge.getProviderRef() + " is already PAID", e.getMessage());
        verify(webhookSender, times(1)).send(any());
    }

    @Test
    void testCannotPayAfterExpiry() {
        Charge charge = chargeService.create(request(NOW.plusMinutes(15)), "PAY-1");
        charge.setExpiresAt(NOW.minusMinutes(1));

        assertThrows(ChargeException.class, () -> chargeService.pay(charge.getProviderRef()));
        assertTrue(chargeService.isExpired(charge));
        verify(webhookSender, never()).send(any());
    }

    @Test
    void testResendKeepsTheEventId() {
        Charge charge = chargeService.create(request(NOW.plusMinutes(15)), "PAY-1");
        chargeService.pay(charge.getProviderRef());
        String eventId = charge.getLastEventId();

        chargeService.resend(charge.getProviderRef());

        assertEquals(eventId, charge.getLastEventId());
        verify(webhookSender, times(2)).send(charge);
    }

    @Test
    void testRejectsBadRequests() {
        assertThrows(
                ChargeException.class,
                () -> chargeService.create(
                        new ChargeRequest("PAY-1", BigDecimal.ZERO, null, null, "http://cb", null, NOW.plusMinutes(1)),
                        "k1"));
        assertThrows(
                ChargeException.class,
                () -> chargeService.create(
                        new ChargeRequest("PAY-1", BigDecimal.TEN, "CASH", null, "http://cb", null, NOW.plusMinutes(1)),
                        "k2"));
        assertThrows(ChargeException.class, () -> chargeService.create(request(NOW.minusMinutes(1)), "k3"));
    }

    private static ChargeRequest request(LocalDateTime expiresAt) {
        return new ChargeRequest(
                "PAY-20261215-0001",
                new BigDecimal("350000"),
                null,
                "Booking BKG-20270109-0001",
                "http://backend/payment/webhook",
                null,
                expiresAt);
    }
}
