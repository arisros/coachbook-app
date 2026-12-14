package com.coachbook.backend.transaction.payment;

import com.coachbook.backend.auth.CurrentUser;
import com.coachbook.backend.base.ServiceException;
import com.coachbook.backend.base.Status;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

// No update or delete: a payment changes only through gateway results, so its history stays trustworthy.
@RestController
@RequestMapping("/payment")
public class PaymentController {

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private PaymentResultHandler resultHandler;

    @Autowired
    private WebhookVerifier webhookVerifier;

    @Autowired
    private ObjectMapper objectMapper;

    @PostMapping("/add")
    public ResponseEntity<PaymentResponse> addPayment(@RequestBody Payment payment, @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(
                new PaymentResponse(List.of(paymentService.addPayment(payment, CurrentUser.from(jwt)))));
    }

    @GetMapping("/getAll")
    public ResponseEntity<PaymentResponse> getAllPayment(
            @RequestParam(required = false) PaymentStatus status, @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(new PaymentResponse(paymentService.getAllPayment(CurrentUser.from(jwt), status)));
    }

    @GetMapping("/getById/{paymentId}")
    public ResponseEntity<PaymentResponse> getPaymentById(
            @PathVariable Long paymentId, @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(
                new PaymentResponse(List.of(paymentService.getPaymentById(paymentId, CurrentUser.from(jwt)))));
    }

    @GetMapping("/{paymentId}/events")
    public ResponseEntity<Map<String, Object>> getEvents(
            @PathVariable Long paymentId, @AuthenticationPrincipal Jwt jwt) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", Status.success());
        body.put("paymentEvent", paymentService.getEvents(paymentId, CurrentUser.from(jwt)));
        return ResponseEntity.ok(body);
    }

    @PostMapping("/checkStatus/{paymentId}")
    public ResponseEntity<PaymentResponse> checkStatus(@PathVariable Long paymentId, @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(
                new PaymentResponse(List.of(paymentService.checkStatus(paymentId, CurrentUser.from(jwt)))));
    }

    // Open to the internet, guarded by the HMAC signature instead of a JWT. Any error answers non 2xx, so mockpay
    // sends the webhook again.
    @PostMapping("/webhook")
    public ResponseEntity<Map<String, Object>> webhook(
            @RequestHeader(value = "X-Timestamp", required = false) String timestamp,
            @RequestHeader(value = "X-Signature", required = false) String signature,
            @RequestBody String body) {
        webhookVerifier.verify(timestamp, signature, body);
        PaymentResult result;
        try {
            result = objectMapper.readValue(body, PaymentResult.class);
        } catch (JsonProcessingException e) {
            throw new ServiceException("Webhook body is not valid JSON");
        }
        String outcome;
        try {
            outcome = resultHandler
                    .apply(result, body, PaymentEventSource.WEBHOOK)
                    .name();
        } catch (IllegalArgumentException e) {
            throw new ServiceException(e.getMessage());
        } catch (DataIntegrityViolationException e) {
            // The same event arrived twice at once; the other request recorded it.
            outcome = "DUPLICATE";
        }
        Map<String, Object> answer = new LinkedHashMap<>();
        answer.put("status", Status.success());
        answer.put("eventId", result.eventId());
        answer.put("result", outcome);
        return ResponseEntity.ok(answer);
    }
}
