package com.coachbook.backend.transaction.payment;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Clock;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

// A webhook is trusted only if X-Signature = hex(HMAC-SHA256(secret, X-Timestamp + "." + body)) and it is recent.
@Component
public class WebhookVerifier {

    @Autowired
    private PaymentProperties properties;

    @Autowired
    private Clock clock;

    public void verify(String timestamp, String signature, String body) {
        if (timestamp == null || signature == null) {
            throw new WebhookException("Headers X-Timestamp and X-Signature are required");
        }
        long sentAt;
        try {
            sentAt = Long.parseLong(timestamp);
        } catch (NumberFormatException e) {
            throw new WebhookException("X-Timestamp must be seconds since 1970");
        }
        String expected = sign(properties.webhookSecret(), sentAt, body);
        // Constant time compare, so the time taken does not reveal how many characters were right.
        if (!MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8), signature.getBytes(StandardCharsets.UTF_8))) {
            throw new WebhookException("Invalid webhook signature");
        }
        long age = clock.instant().getEpochSecond() - sentAt;
        if (Math.abs(age) > properties.webhookMaxAge().toSeconds()) {
            throw new WebhookException("Webhook timestamp is too old or in the future");
        }
    }

    public static String sign(String secret, long timestamp, String body) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal((timestamp + "." + body).getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256 is not available", e);
        }
    }
}
