package com.coachbook.frontend.transaction;

import java.time.LocalDate;

// One box of the week strip on the coach's schedule.
public record DayCell(LocalDate date, String weekday, int sessions, boolean working, boolean selected) {

    public String label() {
        if (sessions > 0) {
            return sessions + " sesi";
        }
        return working ? "kosong" : "libur";
    }
}
