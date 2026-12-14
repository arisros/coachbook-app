package com.coachbook.frontend.master;

// One shape for the backend JSON and for the HTML form: Spring fills it from either.
public record Sport(
        Long sportId,
        String sportName,
        String category,
        String description,
        Integer minPlayers,
        Integer maxPlayers,
        Boolean active,
        String themeColor,
        String icon) {

    // An unchecked checkbox sends nothing, which means false.
    public Sport {
        if (active == null) {
            active = false;
        }
    }

    public static Sport blank() {
        return new Sport(null, null, "OUTDOOR", null, 1, 2, true, "#FF6B1A", "skate");
    }
}
