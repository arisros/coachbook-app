package com.coachbook.backend.master.venue;

public record Coordinate(double latitude, double longitude) {

    private static final double EARTH_RADIUS_KM = 6371.0;

    // Haversine: the distance over the earth's surface, in a straight line rather than by road.
    public double distanceKm(Coordinate other) {
        double dLat = Math.toRadians(other.latitude - latitude);
        double dLon = Math.toRadians(other.longitude - longitude);
        double a = Math.pow(Math.sin(dLat / 2), 2)
                + Math.cos(Math.toRadians(latitude))
                        * Math.cos(Math.toRadians(other.latitude))
                        * Math.pow(Math.sin(dLon / 2), 2);
        return 2 * EARTH_RADIUS_KM * Math.asin(Math.sqrt(a));
    }

    // Null when the venue has no coordinate yet.
    public static Coordinate of(Venue venue) {
        if (venue == null || venue.getLatitude() == null || venue.getLongitude() == null) {
            return null;
        }
        return new Coordinate(venue.getLatitude(), venue.getLongitude());
    }
}
