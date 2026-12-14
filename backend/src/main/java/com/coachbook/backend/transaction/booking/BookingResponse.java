package com.coachbook.backend.transaction.booking;

import com.coachbook.backend.base.Status;
import com.coachbook.backend.transaction.payment.Payment;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

public class BookingResponse {

    private Status status;
    private List<Booking> booking;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<Payment> payment;

    public BookingResponse() {}

    public BookingResponse(List<Booking> booking) {
        this.status = Status.success();
        this.booking = booking;
    }

    public BookingResponse(List<Booking> booking, List<Payment> payment) {
        this(booking);
        this.payment = payment;
    }

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
    }

    public List<Booking> getBooking() {
        return booking;
    }

    public void setBooking(List<Booking> booking) {
        this.booking = booking;
    }

    public List<Payment> getPayment() {
        return payment;
    }

    public void setPayment(List<Payment> payment) {
        this.payment = payment;
    }
}
