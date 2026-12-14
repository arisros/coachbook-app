package com.coachbook.backend.transaction.payment;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("coachbook.payment")
public record PaymentProperties(
        String mockpayUrl,
        String mockpayServerKey,
        String callbackUrl,
        String returnUrl,
        String webhookSecret,
        Duration expiresIn,
        Duration webhookMaxAge) {

    public PaymentProperties {
        if (webhookSecret == null || webhookSecret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException(
                    "coachbook.payment.webhook-secret (WEBHOOK_SECRET) must be at least 32 bytes");
        }
        if (mockpayServerKey == null || mockpayServerKey.length() < 16) {
            throw new IllegalStateException(
                    "coachbook.payment.mockpay-server-key (MOCKPAY_SERVER_KEY) must be at least 16 characters");
        }
    }
}
