package com.coachbook.backend.transaction.payment;

public enum PaymentEventOutcome {
    // Only seen inside the transaction that records the event, before it is decided.
    RECEIVED,
    APPLIED,
    IGNORED,
    REJECTED
}
