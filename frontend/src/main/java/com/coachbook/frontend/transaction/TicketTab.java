package com.coachbook.frontend.transaction;

import java.util.List;

// The three groups on "Booking saya".
public enum TicketTab {
    UPCOMING("Akan datang", List.of("PENDING_PAYMENT", "CONFIRMED")),
    DONE("Selesai", List.of("COMPLETED")),
    CANCELLED("Dibatalkan", List.of("CANCELLED", "EXPIRED"));

    private final String label;
    private final List<String> statuses;

    TicketTab(String label, List<String> statuses) {
        this.label = label;
        this.statuses = statuses;
    }

    public String label() {
        return label;
    }

    public boolean holds(String status) {
        return statuses.contains(status);
    }

    public String key() {
        return name().toLowerCase();
    }

    public static TicketTab of(String key) {
        for (TicketTab tab : values()) {
            if (tab.key().equalsIgnoreCase(key)) {
                return tab;
            }
        }
        return UPCOMING;
    }
}
