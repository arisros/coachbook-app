package com.coachbook.frontend.process;

import com.coachbook.frontend.backend.BackendClient;
import com.coachbook.frontend.master.Json;
import com.coachbook.frontend.master.WeeklyHours;
import com.coachbook.frontend.transaction.AgendaItem;
import com.coachbook.frontend.transaction.BookingView;
import com.coachbook.frontend.transaction.DayCell;
import com.coachbook.frontend.transaction.TrainingPackage;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Component;

// What a logged-in coach sees: their own sessions (the backend filters by the token) and their working hours.
@Component
public class CoachAreaProcess {

    private static final Locale ID = Locale.forLanguageTag("id-ID");

    private final BackendClient backend;
    private final ObjectMapper mapper;

    public CoachAreaProcess(BackendClient backend, ObjectMapper mapper) {
        this.backend = backend;
        this.mapper = mapper;
    }

    // Cancelled and expired bookings are not sessions any more.
    public List<BookingView> sessions() {
        return Json.list(mapper, backend.get("/booking/getAll"), "booking", BookingView.class).stream()
                .filter(b -> !"CANCELLED".equals(b.status()) && !"EXPIRED".equals(b.status()))
                .toList();
    }

    public JsonNode availability(Long coachId) {
        return backend.get("/coach/" + coachId + "/availability").path("availability");
    }

    // Monday to Sunday of the week that holds the day, with the number of sessions on each.
    public List<DayCell> week(LocalDate day, List<BookingView> sessions, JsonNode availability) {
        LocalDate monday = day.minusDays(day.getDayOfWeek().getValue() - 1L);
        List<DayCell> cells = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            LocalDate date = monday.plusDays(i);
            int count = (int) sessions.stream()
                    .filter(b -> date.toString().equals(b.bookingDate()))
                    .count();
            cells.add(new DayCell(
                    date,
                    date.getDayOfWeek().getDisplayName(TextStyle.SHORT, ID),
                    count,
                    works(availability, date.getDayOfWeek().getValue()),
                    date.equals(day)));
        }
        return cells;
    }

    // The sessions of a day in time order, with the free time of the working hours between them.
    public List<AgendaItem> agenda(LocalDate day, List<BookingView> sessions, JsonNode availability) {
        List<BookingView> today = sessions.stream()
                .filter(b -> day.toString().equals(b.bookingDate()))
                .sorted(Comparator.comparing(BookingView::startTime))
                .toList();
        List<AgendaItem> items = new ArrayList<>();
        List<LocalTime[]> windows = new ArrayList<>();
        for (JsonNode row : availability) {
            if (row.path("dayOfWeek").asInt() == day.getDayOfWeek().getValue()) {
                windows.add(new LocalTime[] {
                    LocalTime.parse(row.path("startTime").asText()),
                    LocalTime.parse(row.path("endTime").asText())
                });
            }
        }
        windows.sort(Comparator.comparing(w -> w[0]));
        for (BookingView session : today) {
            items.add(new AgendaItem(session.startTime(), session.endTime(), session));
        }
        for (LocalTime[] window : windows) {
            LocalTime cursor = window[0];
            for (BookingView session : today) {
                LocalTime start = LocalTime.parse(session.startTime());
                LocalTime end = LocalTime.parse(session.endTime());
                if (end.isAfter(cursor) && start.isBefore(window[1])) {
                    if (start.isAfter(cursor)) {
                        items.add(new AgendaItem(cursor.toString(), start.toString(), null));
                    }
                    cursor = end.isAfter(cursor) ? end : cursor;
                }
            }
            if (cursor.isBefore(window[1])) {
                items.add(new AgendaItem(cursor.toString(), window[1].toString(), null));
            }
        }
        items.sort(Comparator.comparing(AgendaItem::start));
        return items;
    }

    public List<String> hoursText(JsonNode availability) {
        return WeeklyHours.toText(availability);
    }

    public List<TrainingPackage> ownPackages(Long coachId) {
        return Json.list(mapper, backend.get("/package/getAll"), "trainingPackage", TrainingPackage.class).stream()
                .filter(p -> coachId.equals(p.coach().coachId()))
                .toList();
    }

    private static boolean works(JsonNode availability, int dayOfWeek) {
        for (JsonNode row : availability) {
            if (row.path("dayOfWeek").asInt() == dayOfWeek) {
                return true;
            }
        }
        return false;
    }
}
