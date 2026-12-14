package com.coachbook.backend.transaction.payment;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// The body mockpay signs and posts; a status check is turned into the same shape.
public record PaymentResult(
        String eventId, String type, String providerRef, String reference, BigDecimal amount, LocalDateTime paidAt) {

    public static final String PAID = "payment.paid";
    public static final String FAILED = "payment.failed";
}
