package com.coachbook.frontend.transaction;

// The small pieces of related records that the backend nests inside a package, booking or payment.
public final class Refs {

    public record CoachRef(Long coachId, String coachName, Double rating, Integer experienceYears) {}

    public record SportRef(Long sportId, String sportName, String icon) {}

    public record VenueRef(Long venueId, String venueName, String city, Double latitude, Double longitude) {}

    public record CustomerRef(Long customerId, String customerNumber, String customerName) {}

    public record PackageRef(Long packageId, String packageName, SportRef sport) {}

    private Refs() {}
}
