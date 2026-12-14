package com.coachbook.backend.transaction.booking;

import com.coachbook.backend.base.Status;
import java.util.List;

public class BookingResponse {

    private Status status;
    private List<Booking> booking;

    public BookingResponse() {}

    public BookingResponse(List<Booking> booking) {
        this.status = Status.success();
        this.booking = booking;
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
}
