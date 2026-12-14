package com.coachbook.mockpay.charge;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ChargeRequest(
        String reference,
        BigDecimal amount,
        String method,
        String description,
        String callbackUrl,
        String returnUrl,
        LocalDateTime expiresAt) {}
