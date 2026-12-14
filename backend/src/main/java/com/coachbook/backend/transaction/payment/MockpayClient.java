package com.coachbook.backend.transaction.payment;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

// The only class that talks to the gateway, so a real gateway would replace just this one.
@Component
public class MockpayClient {

    public record Charge(
            String providerRef,
            String checkoutUrl,
            String status,
            BigDecimal amount,
            LocalDateTime paidAt,
            String lastEventId) {}

    @Autowired
    private RestTemplate mockpayRestTemplate;

    @Autowired
    private PaymentProperties properties;

    // Idempotency-Key = payment number: a retried request returns the charge made the first time.
    public Charge createCharge(Payment payment) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("reference", payment.getPaymentNumber());
        body.put("amount", payment.getAmount());
        body.put("method", payment.getMethod());
        body.put("description", "CoachBook " + payment.getBooking().getBookingNumber());
        body.put("callbackUrl", properties.callbackUrl());
        body.put("returnUrl", blankToNull(properties.returnUrl()));
        body.put("expiresAt", payment.getExpiresAt());
        HttpHeaders headers = headers();
        headers.set("Idempotency-Key", payment.getPaymentNumber());
        return call(HttpMethod.POST, "/charges", new HttpEntity<>(body, headers));
    }

    public Charge getCharge(String providerRef) {
        return call(HttpMethod.GET, "/charges/" + providerRef, new HttpEntity<>(headers()));
    }

    private Charge call(HttpMethod method, String path, HttpEntity<?> request) {
        try {
            Charge charge = mockpayRestTemplate
                    .exchange(properties.mockpayUrl() + path, method, request, Charge.class)
                    .getBody();
            if (charge == null) {
                throw new MockpayException("mockpay returned an empty answer");
            }
            return charge;
        } catch (HttpClientErrorException e) {
            throw new MockpayException("mockpay refused the request: " + e.getResponseBodyAsString());
        } catch (RestClientException e) {
            throw new MockpayException("mockpay cannot be reached: " + e.getMessage());
        }
    }

    private HttpHeaders headers() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(properties.mockpayServerKey());
        return headers;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
