package com.coachbook.backend.transaction.payment;

public class WebhookException extends RuntimeException {

    public WebhookException(String message) {
        super(message);
    }
}
