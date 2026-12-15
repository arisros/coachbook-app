package com.coachbook.frontend.master;

public record Venue(
        Long venueId,
        String venueName,
        String address,
        String city,
        Double latitude,
        Double longitude,
        String gmapsUrl,
        String phoneNumber,
        Integer courtCount,
        String openTime,
        String closeTime) {

    public static Venue blank() {
        return new Venue(null, null, null, null, null, null, null, null, 1, "06:00", "22:00");
    }

    public boolean hasCoordinate() {
        return latitude != null && longitude != null;
    }

    public String mapsUrl() {
        return MapsLink.to(latitude, longitude, venueName, city);
    }
}
