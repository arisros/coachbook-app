package com.coachbook.frontend.transaction;

import com.coachbook.frontend.transaction.Refs.CoachRef;
import com.coachbook.frontend.transaction.Refs.SportRef;
import com.coachbook.frontend.transaction.Refs.VenueRef;
import java.math.BigDecimal;

// A package as the backend returns it, with its coach, sport and venue inside.
public record TrainingPackage(
        Long packageId,
        String packageNumber,
        CoachRef coach,
        SportRef sport,
        VenueRef venue,
        String packageName,
        Integer durationMinutes,
        Integer maxParticipants,
        BigDecimal price,
        Boolean active) {

    public boolean isActive() {
        return Boolean.TRUE.equals(active);
    }

    public PackageForm toForm() {
        return new PackageForm(
                packageId,
                coach.coachId(),
                coach.coachName(),
                sport.sportId(),
                sport.sportName(),
                venue.venueId(),
                venue.venueName(),
                packageName,
                durationMinutes,
                maxParticipants,
                price,
                isActive());
    }
}
