package com.coachbook.backend.master.venue;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class GmapsUrlParserTest {

    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            value = {
                "https://www.google.com/maps/place/X/@-6.23,106.74,17z/data=!3d-6.2349!4d106.7472 | -6.2349 | 106.7472",
                "https://www.google.com/maps/@-6.2187,106.8016,15z | -6.2187 | 106.8016",
                "https://www.google.com/maps?q=-6.2,106.81 | -6.2 | 106.81",
                "https://www.google.com/maps/search/?api=1&query=-6.2%2C106.81 | -6.2 | 106.81",
                "https://maps.google.com/?ll=51.5007,-0.1246 | 51.5007 | -0.1246"
            })
    void testParseReadsCoordinate(String url, double latitude, double longitude) {
        Optional<Coordinate> coordinate = GmapsUrlParser.parse(url);

        assertTrue(coordinate.isPresent());
        assertEquals(latitude, coordinate.get().latitude());
        assertEquals(longitude, coordinate.get().longitude());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"https://www.google.com/maps/place/Lapangan+Kampus", "not a url"})
    void testParseWithoutCoordinate(String url) {
        assertFalse(GmapsUrlParser.parse(url).isPresent());
    }

    @Test
    void testIsShortLink() {
        assertTrue(GmapsUrlParser.isShortLink("https://maps.app.goo.gl/AbCdEf123"));
        assertTrue(GmapsUrlParser.isShortLink("https://goo.gl/maps/AbCdEf123"));
        assertFalse(GmapsUrlParser.isShortLink("https://www.google.com/maps/@-6.2,106.8,15z"));
    }
}
