package com.coachbook.frontend.transaction;

import java.math.BigDecimal;

public record PaymentView(
        Long paymentId,
        String paymentNumber,
        BookingView booking,
        BigDecimal amount,
        String method,
        String status,
        String providerRef,
        String checkoutUrl,
        String expiresAt,
        String paidAt) {

    public StatusLabel.Label statusLabel() {
        return StatusLabel.payment(status);
    }

    public boolean isOpen() {
        return "PENDING".equals(status);
    }
}
