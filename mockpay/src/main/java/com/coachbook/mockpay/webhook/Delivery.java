package com.coachbook.mockpay.webhook;

import java.time.LocalDateTime;

public record Delivery(int attempt, LocalDateTime at, String eventId, String result) {}
