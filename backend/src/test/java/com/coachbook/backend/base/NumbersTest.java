package com.coachbook.backend.base;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class NumbersTest {

    @Test
    void testNumbersComeFromTheId() {
        assertEquals("BKG-20270109-0042", Numbers.dated("BKG", LocalDate.of(2027, 1, 9), 42));
        assertEquals("PKT-20261214-12345", Numbers.dated("PKT", LocalDate.of(2026, 12, 14), 12345));
        assertEquals("CUS-0007", Numbers.plain("CUS", 7));
    }

    @Test
    void testPlaceholderFitsTheShortestNumberColumn() {
        String placeholder = Numbers.placeholder();

        assertEquals(12, placeholder.length());
        assertNotEquals(placeholder, Numbers.placeholder());
    }
}
