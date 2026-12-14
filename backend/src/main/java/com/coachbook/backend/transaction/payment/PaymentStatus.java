package com.coachbook.backend.transaction.payment;

public enum PaymentStatus {
    PENDING,
    PAID,
    FAILED,
    EXPIRED,
    // Money arrived but the booking was already cancelled, expired or paid by another payment.
    REFUND_DUE
}
