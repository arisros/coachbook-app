package com.coachbook.mockpay.charge;

import com.coachbook.mockpay.MockpayProperties;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

// The merchant API: only callers holding the server key (the CoachBook backend) may create or read charges.
@RestController
public class ChargeApiController {

    private final ChargeService chargeService;
    private final MockpayProperties properties;

    public ChargeApiController(ChargeService chargeService, MockpayProperties properties) {
        this.chargeService = chargeService;
        this.properties = properties;
    }

    @PostMapping("/charges")
    public ResponseEntity<?> create(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestBody ChargeRequest request) {
        if (!authorized(authorization)) {
            return unauthorized();
        }
        return ResponseEntity.ok(chargeService.create(request, idempotencyKey));
    }

    @GetMapping("/charges/{providerRef}")
    public ResponseEntity<?> get(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable String providerRef) {
        if (!authorized(authorization)) {
            return unauthorized();
        }
        return ResponseEntity.ok(chargeService.get(providerRef));
    }

    @ExceptionHandler(ChargeException.class)
    public ResponseEntity<Map<String, String>> badRequest(ChargeException e) {
        return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
    }

    private boolean authorized(String authorization) {
        String expected = "Bearer " + properties.serverKey();
        return authorization != null
                && MessageDigest.isEqual(
                        expected.getBytes(StandardCharsets.UTF_8), authorization.getBytes(StandardCharsets.UTF_8));
    }

    private static ResponseEntity<Map<String, String>> unauthorized() {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Invalid server key"));
    }
}
