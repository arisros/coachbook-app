package com.coachbook.backend.transaction.booking;

import java.util.EnumSet;
import java.util.Set;

public enum BookingStatus {
    PENDING_PAYMENT,
    CONFIRMED,
    COMPLETED,
    CANCELLED,
    EXPIRED;

    // Bookings in these states hold their slot; cancelled and expired ones free it again.
    public static final Set<BookingStatus> HOLDS_SLOT = EnumSet.of(PENDING_PAYMENT, CONFIRMED, COMPLETED);

    public boolean canMoveTo(BookingStatus next) {
        return switch (this) {
            case PENDING_PAYMENT -> next == CONFIRMED || next == CANCELLED || next == EXPIRED;
            case CONFIRMED -> next == COMPLETED || next == CANCELLED;
            case COMPLETED, CANCELLED, EXPIRED -> false;
        };
    }
}
