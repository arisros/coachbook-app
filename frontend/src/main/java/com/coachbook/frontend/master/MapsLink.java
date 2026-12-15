package com.coachbook.frontend.master;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

// A Google Maps link to a place: directions to its coordinate, or a search for its name and city without one.
public final class MapsLink {

    private MapsLink() {}

    public static String to(Double latitude, Double longitude, String name, String city) {
        if (latitude != null && longitude != null) {
            return "https://www.google.com/maps/dir/?api=1&destination=" + latitude + "," + longitude;
        }
        String place = name + (city == null ? "" : ", " + city);
        return "https://www.google.com/maps/search/?api=1&query=" + URLEncoder.encode(place, StandardCharsets.UTF_8);
    }
}
