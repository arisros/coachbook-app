package com.coachbook.mockpay.webhook;

import com.coachbook.mockpay.MockpayProperties;
import com.coachbook.mockpay.charge.Charge;
import com.coachbook.mockpay.charge.ChargeStatus;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.RestTemplate;

// Posts the payment result to the merchant's callbackUrl. Anything but a 2xx answer is retried later.
@Component
public class WebhookSender {

    private static final Logger log = LoggerFactory.getLogger(WebhookSender.class);

    private final MockpayProperties properties;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final RestTemplate restTemplate;
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();

    public WebhookSender(
            MockpayProperties properties, ObjectMapper objectMapper, Clock clock, RestTemplateBuilder builder) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.clock = clock;
        this.restTemplate = builder.connectTimeout(Duration.ofSeconds(3))
                .readTimeout(Duration.ofSeconds(5))
                .build();
    }

    public void send(Charge charge) {
        String body = eventBody(charge);
        scheduler.execute(() -> attempt(charge, charge.getLastEventId(), body, 1));
    }

    public String eventBody(Charge charge) {
        Map<String, Object> event = new LinkedHashMap<>();
        event.put("eventId", charge.getLastEventId());
        event.put("type", charge.getStatus() == ChargeStatus.PAID ? "payment.paid" : "payment.failed");
        event.put("providerRef", charge.getProviderRef());
        event.put("reference", charge.getReference());
        event.put("amount", charge.getAmount());
        event.put("paidAt", charge.getPaidAt());
        try {
            return objectMapper.writeValueAsString(event);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Cannot write the webhook event", e);
        }
    }

    private void attempt(Charge charge, String eventId, String body, int attempt) {
        long timestamp = clock.instant().getEpochSecond();
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("X-Timestamp", Long.toString(timestamp));
        headers.set("X-Signature", Signature.sign(properties.webhookSecret(), timestamp, body));
        String result;
        try {
            result = Integer.toString(restTemplate
                    .postForEntity(charge.getCallbackUrl(), new HttpEntity<>(body, headers), String.class)
                    .getStatusCode()
                    .value());
        } catch (RestClientResponseException e) {
            result = Integer.toString(e.getStatusCode().value());
        } catch (RuntimeException e) {
            result = "no answer (" + e.getClass().getSimpleName() + ")";
        }
        charge.getDeliveries().add(new Delivery(attempt, LocalDateTime.now(clock), eventId, result));
        log.info("webhook {} for {} attempt {}: {}", eventId, charge.getProviderRef(), attempt, result);

        boolean delivered = result.startsWith("2");
        if (!delivered && attempt <= properties.webhookRetryDelays().size()) {
            Duration delay = properties.webhookRetryDelays().get(attempt - 1);
            scheduler.schedule(
                    () -> attempt(charge, eventId, body, attempt + 1), delay.toMillis(), TimeUnit.MILLISECONDS);
        }
    }
}
