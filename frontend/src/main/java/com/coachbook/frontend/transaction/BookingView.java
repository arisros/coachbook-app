package com.coachbook.frontend.transaction;

import com.coachbook.frontend.transaction.Refs.CoachRef;
import com.coachbook.frontend.transaction.Refs.CustomerRef;
import com.coachbook.frontend.transaction.Refs.PackageRef;
import com.coachbook.frontend.transaction.Refs.VenueRef;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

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

    // Directions to the venue: its coordinate when it has one, otherwise a search for its name and city.
    public String mapsUrl() {
        if (venue == null) {
            return null;
        }
        if (venue.latitude() != null && venue.longitude() != null) {
            return "https://www.google.com/maps/dir/?api=1&destination=" + venue.latitude() + "," + venue.longitude();
        }
        String place = venue.venueName() + (venue.city() == null ? "" : ", " + venue.city());
        return "https://www.google.com/maps/search/?api=1&query=" + URLEncoder.encode(place, StandardCharsets.UTF_8);
    }

    public boolean canMove() {
        return isPending() || isConfirmed();
    }
}
