package com.coachbook.frontend.process;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

import com.coachbook.frontend.backend.BackendClient;
import com.coachbook.frontend.transaction.AgendaItem;
import com.coachbook.frontend.transaction.BookingView;
import com.coachbook.frontend.transaction.DayCell;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;

class CoachAreaProcessTest {

    private final com.fasterxml.jackson.databind.ObjectMapper json =
            Jackson2ObjectMapperBuilder.json().build();
    private final CoachAreaProcess process = new CoachAreaProcess(mock(BackendClient.class), json);

    // 2027-01-11 is a Monday.
    private static final LocalDate MONDAY = LocalDate.of(2027, 1, 11);

    private JsonNode availability() throws Exception {
        return json.readTree("[{\"dayOfWeek\":1,\"startTime\":\"06:00\",\"endTime\":\"11:00\"},"
                + "{\"dayOfWeek\":1,\"startTime\":\"15:00\",\"endTime\":\"18:00\"},"
                + "{\"dayOfWeek\":2,\"startTime\":\"06:00\",\"endTime\":\"11:00\"}]");
    }

    private static BookingView session(long id, String date, String start, String end, String status) {
        return new BookingView(
                id, "BKG-" + id, null, null, null, null, date, start, end, 90, 1, null, status, null, null);
    }

    @Test
    void testFreeTimeFillsTheGapsAroundSessions() throws Exception {
        List<BookingView> sessions = List.of(
                session(1, "2027-01-11", "07:00", "08:30", "COMPLETED"),
                session(2, "2027-01-11", "10:00", "11:00", "CONFIRMED"));

        List<AgendaItem> agenda = process.agenda(MONDAY, sessions, availability());

        assertEquals(
                List.of(
                        "06:00-07:00 free",
                        "07:00-08:30 session",
                        "08:30-10:00 free",
                        "10:00-11:00 session",
                        "15:00-18:00 free"),
                agenda.stream()
                        .map(i -> i.start() + "-" + i.end() + (i.isFree() ? " free" : " session"))
                        .toList());
    }

    @Test
    void testADayWithoutHoursOrSessionsIsEmpty() throws Exception {
        assertTrue(process.agenda(MONDAY.plusDays(2), List.of(), availability()).isEmpty());
    }

    @Test
    void testASessionOutsideTheHoursStillShows() throws Exception {
        List<AgendaItem> agenda = process.agenda(
                MONDAY, List.of(session(3, "2027-01-11", "12:00", "13:30", "CONFIRMED")), availability());

        assertTrue(agenda.stream().anyMatch(i -> !i.isFree() && i.start().equals("12:00")));
    }

    @Test
    void testWeekStripCountsSessionsAndMarksDaysOff() throws Exception {
        List<DayCell> week = process.week(
                MONDAY.plusDays(2),
                List.of(
                        session(1, "2027-01-11", "07:00", "08:30", "CONFIRMED"),
                        session(2, "2027-01-11", "09:00", "10:00", "CONFIRMED")),
                availability());

        assertEquals(7, week.size());
        assertEquals(MONDAY, week.get(0).date());
        assertEquals("2 sesi", week.get(0).label());
        assertEquals("kosong", week.get(1).label());
        assertEquals("libur", week.get(2).label());
        assertTrue(week.get(2).selected());
        assertFalse(week.get(0).selected());
    }
}
