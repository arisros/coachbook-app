package com.coachbook.frontend.master;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class WeeklyHoursTest {

    private final ObjectMapper json = new ObjectMapper();

    @Test
    void testBackendRowsBecomeOneLinePerDay() throws Exception {
        var rows = json.readTree("[{\"dayOfWeek\":1,\"startTime\":\"06:00\",\"endTime\":\"11:00\"},"
                + "{\"dayOfWeek\":1,\"startTime\":\"15:00\",\"endTime\":\"18:00\"},"
                + "{\"dayOfWeek\":6,\"startTime\":\"05:30\",\"endTime\":\"12:00\"}]");

        assertEquals(List.of("06:00-11:00, 15:00-18:00", "", "", "", "", "05:30-12:00", ""), WeeklyHours.toText(rows));
        assertEquals(List.of("Sen", "Sab"), WeeklyHours.workDays(rows));
    }

    @Test
    void testLinesBecomeBackendRows() {
        List<Map<String, Object>> rows =
                WeeklyHours.toRows(List.of("6:00 - 9:00, 15:00-17:30", "", "08:00-10:00", "", "", "", ""));

        assertEquals(3, rows.size());
        assertEquals(Map.of("dayOfWeek", 1, "startTime", "06:00", "endTime", "09:00"), rows.get(0));
        assertEquals(Map.of("dayOfWeek", 1, "startTime", "15:00", "endTime", "17:30"), rows.get(1));
        assertEquals(Map.of("dayOfWeek", 3, "startTime", "08:00", "endTime", "10:00"), rows.get(2));
    }

    @Test
    void testBlankWeekMeansNoHours() {
        assertEquals(List.of(), WeeklyHours.toRows(WeeklyHours.empty()));
        assertEquals(List.of(), WeeklyHours.toRows(null));
    }

    @Test
    void testBadLineNamesItsDay() {
        IllegalArgumentException e = assertThrows(
                IllegalArgumentException.class, () -> WeeklyHours.toRows(List.of("", "", "pagi", "", "", "", "")));

        assertEquals("Rabu: \"pagi\" bukan jam yang benar, tulis seperti 06:00-11:00", e.getMessage());
    }

    @Test
    void testImpossibleTimeIsRefused() {
        assertThrows(
                IllegalArgumentException.class,
                () -> WeeklyHours.toRows(List.of("25:00-26:00", "", "", "", "", "", "")));
    }
}
