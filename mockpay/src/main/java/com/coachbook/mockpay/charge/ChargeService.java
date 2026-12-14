package com.coachbook.mockpay.charge;

import com.coachbook.mockpay.MockpayProperties;
import com.coachbook.mockpay.webhook.WebhookSender;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;

// Charges live in memory: a restart forgets them, which is fine for a simulated gateway.
@Service
public class ChargeService {

    private static final Set<String> METHODS = Set.of("QRIS", "VA", "EWALLET");

    private final Map<String, Charge> byRef = new ConcurrentHashMap<>();
    private final Map<String, Charge> byIdempotencyKey = new ConcurrentHashMap<>();
    private final MockpayProperties properties;
    private final WebhookSender webhookSender;
    private final Clock clock;

    public ChargeService(MockpayProperties properties, WebhookSender webhookSender, Clock clock) {
        this.properties = properties;
        this.webhookSender = webhookSender;
        this.clock = clock;
    }

    // The same Idempotency-Key returns the charge made the first time instead of a second charge.
    public Charge create(ChargeRequest request, String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new ChargeException("Header Idempotency-Key is required");
        }
        validate(request);
        return byIdempotencyKey.computeIfAbsent(idempotencyKey, key -> {
            Charge charge = new Charge();
            charge.setProviderRef(
                    "mp_" + UUID.randomUUID().toString().replace("-", "").substring(0, 10));
            charge.setReference(request.reference());
            charge.setAmount(request.amount());
            charge.setMethod(request.method() == null ? "QRIS" : request.method());
            charge.setDescription(request.description());
            charge.setCallbackUrl(request.callbackUrl());
            charge.setReturnUrl(request.returnUrl());
            charge.setStatus(ChargeStatus.PENDING);
            charge.setCreatedAt(LocalDateTime.now(clock));
            charge.setExpiresAt(request.expiresAt());
            charge.setCheckoutUrl(properties.publicUrl() + "/checkout/" + charge.getProviderRef());
            byRef.put(charge.getProviderRef(), charge);
            return charge;
        });
    }

    public Charge get(String providerRef) {
        Charge charge = byRef.get(providerRef);
        if (charge == null) {
            throw new ChargeException("Charge " + providerRef + " not found");
        }
        return charge;
    }

    public List<Charge> recent() {
        return byRef.values().stream()
                .sorted(Comparator.comparing(Charge::getCreatedAt).reversed())
                .limit(50)
                .toList();
    }

    public boolean isExpired(Charge charge) {
        return charge.getStatus() == ChargeStatus.PENDING
                && LocalDateTime.now(clock).isAfter(charge.getExpiresAt());
    }

    public Charge pay(String providerRef) {
        return finish(providerRef, ChargeStatus.PAID);
    }

    public Charge fail(String providerRef) {
        return finish(providerRef, ChargeStatus.FAILED);
    }

    // Sends the last result again with the same event id, like the "resend webhook" button of real gateways.
    public Charge resend(String providerRef) {
        Charge charge = get(providerRef);
        if (charge.getLastEventId() == null) {
            throw new ChargeException("Charge " + providerRef + " has no result to send yet");
        }
        webhookSender.send(charge);
        return charge;
    }

    private Charge finish(String providerRef, ChargeStatus result) {
        Charge charge = get(providerRef);
        synchronized (charge) {
            if (charge.getStatus() != ChargeStatus.PENDING) {
                throw new ChargeException("Charge " + providerRef + " is already " + charge.getStatus());
            }
            if (isExpired(charge)) {
                throw new ChargeException("Charge " + providerRef + " expired at " + charge.getExpiresAt());
            }
            charge.setStatus(result);
            if (result == ChargeStatus.PAID) {
                charge.setPaidAt(LocalDateTime.now(clock).withNano(0));
            }
            charge.setLastEventId("evt_" + UUID.randomUUID().toString().replace("-", ""));
        }
        webhookSender.send(charge);
        return charge;
    }

    private void validate(ChargeRequest request) {
        if (request.reference() == null || request.reference().isBlank()) {
            throw new ChargeException("Field reference is required");
        }
        if (request.amount() == null || request.amount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ChargeException("Field amount must be more than 0");
        }
        if (request.method() != null && !METHODS.contains(request.method())) {
            throw new ChargeException("Field method must be one of " + METHODS);
        }
        if (request.callbackUrl() == null || !request.callbackUrl().startsWith("http")) {
            throw new ChargeException("Field callbackUrl must be an http(s) URL");
        }
        if (request.expiresAt() == null || !request.expiresAt().isAfter(LocalDateTime.now(clock))) {
            throw new ChargeException("Field expiresAt must be in the future");
        }
    }
}
