package com.coachbook.frontend.transaction;

import java.math.BigDecimal;

// The package form. The three pickers show a name but send an id; the labels only keep the text when the form reopens.
public record PackageForm(
        Long packageId,
        Long coachId,
        String coachLabel,
        Long sportId,
        String sportLabel,
        Long venueId,
        String venueLabel,
        String packageName,
        Integer durationMinutes,
        Integer maxParticipants,
        BigDecimal price,
        Boolean active) {

    public PackageForm {
        if (active == null) {
            active = false;
        }
    }

    public static PackageForm blank() {
        return new PackageForm(null, null, null, null, null, null, null, null, 60, 2, null, true);
    }
}
