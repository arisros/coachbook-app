package com.coachbook.frontend.transaction;

// One line of a coach's day: a session, or free time inside the working hours.
public record AgendaItem(String start, String end, BookingView booking) {

    public boolean isFree() {
        return booking == null;
    }
}
