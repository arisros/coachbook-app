package com.coachbook.frontend.transaction;

import java.util.Map;

// Indonesian text and badge style for each booking and payment status.
public final class StatusLabel {

    public record Label(String text, String css) {}

    private static final Map<String, Label> BOOKING = Map.of(
            "PENDING_PAYMENT", new Label("Menunggu bayar", "st-pending"),
            "CONFIRMED", new Label("Terkonfirmasi", "st-confirmed"),
            "COMPLETED", new Label("Selesai", "st-done"),
            "CANCELLED", new Label("Dibatalkan", "st-cancelled"),
            "EXPIRED", new Label("Kedaluwarsa", "st-expired"));

    private static final Map<String, Label> PAYMENT = Map.of(
            "PENDING", new Label("Menunggu", "st-pending"),
            "PAID", new Label("Dibayar", "st-confirmed"),
            "FAILED", new Label("Gagal", "st-cancelled"),
            "EXPIRED", new Label("Kedaluwarsa", "st-expired"),
            "REFUND_DUE", new Label("Perlu refund", "st-pending"));

    private StatusLabel() {}

    public static Label booking(String status) {
        return BOOKING.getOrDefault(status, new Label(status, "st-pending"));
    }

    public static Label payment(String status) {
        return PAYMENT.getOrDefault(status, new Label(status, "st-pending"));
    }
}
