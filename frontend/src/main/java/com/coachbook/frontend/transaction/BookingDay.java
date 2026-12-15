package com.coachbook.frontend.transaction;

// One box of the day strip on the new booking page.
public record BookingDay(
        String date, String weekday, int dayOfMonth, String month, boolean working, boolean selected) {}
