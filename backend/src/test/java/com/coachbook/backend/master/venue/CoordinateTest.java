package com.coachbook.backend.master.venue;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class CoordinateTest {

    private static final Coordinate KEMANG = new Coordinate(-6.2615, 106.8131);
    private static final Coordinate SENAYAN = new Coordinate(-6.2186, 106.8023);
    private static final Coordinate KUTA = new Coordinate(-8.7184, 115.1686);

    @Test
    void testDistanceToSelfIsZero() {
        assertEquals(0.0, KEMANG.distanceKm(KEMANG), 1e-9);
    }

    @Test
    void testDistanceInsideJakarta() {
        assertEquals(4.92, KEMANG.distanceKm(SENAYAN), 0.05);
    }

    @Test
    void testDistanceIsSymmetric() {
        assertEquals(KEMANG.distanceKm(KUTA), KUTA.distanceKm(KEMANG), 1e-9);
    }

    @Test
    void testDistanceJakartaToBali() {
        // Straight line, so shorter than by road; about 960 km.
        assertEquals(960, KEMANG.distanceKm(KUTA), 15);
    }

    @Test
    void testOfVenueWithoutCoordinateIsNull() {
        Venue venue = new Venue();
        venue.setLatitude(-6.2);

        assertNull(Coordinate.of(venue));
        assertNull(Coordinate.of(null));
    }
}
