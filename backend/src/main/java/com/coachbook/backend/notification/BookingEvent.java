package com.coachbook.backend.notification;

import com.coachbook.backend.transaction.booking.Booking;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDate;
import java.time.LocalTime;

// What other parts of the system hear about a booking, e.g. booking.confirmed.
public record BookingEvent(
        String type,
        Long bookingId,
        String bookingNumber,
        String customerName,
        String customerEmail,
        String coachName,
        LocalDate bookingDate,
        @JsonFormat(pattern = "HH:mm") LocalTime startTime) {

    public static final String CONFIRMED = "booking.confirmed";
    public static final String CANCELLED = "booking.cancelled";
    public static final String EXPIRED = "booking.expired";
    public static final String COMPLETED = "booking.completed";

    public static BookingEvent of(String type, Booking booking) {
        return new BookingEvent(
                type,
                booking.getBookingId(),
                booking.getBookingNumber(),
                booking.getCustomer().getCustomerName(),
                booking.getCustomer().getEmail(),
                booking.getCoach().getCoachName(),
                booking.getBookingDate(),
                booking.getStartTime());
    }
}
