package com.coachbook.frontend.master;

public record Coach(
        Long coachId,
        String coachName,
        String phoneNumber,
        String email,
        Integer experienceYears,
        Double rating,
        String bio,
        Boolean active) {

    // An unchecked checkbox sends nothing, which means false.
    public Coach {
        if (active == null) {
            active = false;
        }
    }

    public static Coach blank() {
        return new Coach(null, null, null, null, 0, 4.5, null, true);
    }
}
