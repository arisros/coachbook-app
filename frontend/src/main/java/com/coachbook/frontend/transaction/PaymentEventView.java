package com.coachbook.frontend.transaction;

public record PaymentEventView(
        Long id, String eventId, String type, String source, String outcome, String rawPayload, String receivedAt) {}
