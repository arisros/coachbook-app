package com.coachbook.mockpay;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("mockpay")
public record MockpayProperties(
        String serverKey,
        String webhookSecret,
        String publicUrl,
        List<Duration> webhookRetryDelays,
        Boolean indexEnabled) {

    public MockpayProperties {
        if (serverKey == null || serverKey.length() < 16) {
            throw new IllegalStateException("mockpay.server-key (MOCKPAY_SERVER_KEY) must be at least 16 characters");
        }
        if (webhookSecret == null || webhookSecret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("mockpay.webhook-secret (WEBHOOK_SECRET) must be at least 32 bytes");
        }
        if (indexEnabled == null) {
            indexEnabled = true;
        }
        if (webhookRetryDelays == null) {
            webhookRetryDelays = List.of();
        }
    }
}
