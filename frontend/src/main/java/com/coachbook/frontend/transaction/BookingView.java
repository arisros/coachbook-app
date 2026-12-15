package com.coachbook.frontend.transaction;

import com.coachbook.frontend.master.MapsLink;
import com.coachbook.frontend.transaction.Refs.CoachRef;
import com.coachbook.frontend.transaction.Refs.CustomerRef;
import com.coachbook.frontend.transaction.Refs.PackageRef;
import com.coachbook.frontend.transaction.Refs.VenueRef;
import java.math.BigDecimal;

public record BookingView(
        Long bookingId,
        String bookingNumber,
        CustomerRef customer,
        PackageRef trainingPackage,
        CoachRef coach,
        VenueRef venue,
        String bookingDate,
        String startTime,
        String endTime,
        Integer durationMinutes,
        Integer participants,
        BigDecimal totalPrice,
        String status,
        String notes,
        String cancelledReason) {

    public String customerName() {
        return customer == null ? null : customer.customerName();
    }

    public StatusLabel.Label statusLabel() {
        return StatusLabel.booking(status);
    }

    public boolean isPending() {
        return "PENDING_PAYMENT".equals(status);
    }

    public boolean isConfirmed() {
        return "CONFIRMED".equals(status);
    }

    // Only bookings that never received money may be deleted.
    public boolean canDelete() {
        return !"CONFIRMED".equals(status) && !"COMPLETED".equals(status);
    }

    public boolean canCancel() {
        return isPending() || isConfirmed();
    }

    public String sportIcon() {
        return trainingPackage == null || trainingPackage.sport() == null
                ? "skate"
                : trainingPackage.sport().icon();
    }

    public String mapsUrl() {
        return venue == null ? null : MapsLink.to(venue.latitude(), venue.longitude(), venue.venueName(), venue.city());
    }

    public boolean canMove() {
        return isPending() || isConfirmed();
    }
}
