package com.coachbook.frontend.process;

import com.coachbook.frontend.backend.BackendClient;
import com.coachbook.frontend.backend.BackendException;
import com.coachbook.frontend.master.Coach;
import com.coachbook.frontend.master.Json;
import com.coachbook.frontend.master.SportTag;
import com.coachbook.frontend.master.WeeklyHours;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.springframework.stereotype.Component;

@Component
public class CoachProcess {

    public record Row(Coach coach, List<SportTag> sports, List<String> workDays) {}

    // The coach is saved but the week was refused; the form reopens on this coach.
    public static class WeekRejected extends RuntimeException {

        private final Long coachId;

        public WeekRejected(Long coachId, String message) {
            super(message);
            this.coachId = coachId;
        }

        public Long coachId() {
            return coachId;
        }
    }

    private final BackendClient backend;
    private final ObjectMapper mapper;

    public CoachProcess(BackendClient backend, ObjectMapper mapper) {
        this.backend = backend;
        this.mapper = mapper;
    }

    // One availability call per coach: fine for an admin list of a few dozen coaches.
    public List<Row> getAll(String q, String sport) {
        Map<Long, Set<String>> sportsByCoach = new TreeMap<>();
        for (JsonNode trainingPackage : backend.get("/package/getAll").path("trainingPackage")) {
            sportsByCoach
                    .computeIfAbsent(
                            trainingPackage.path("coach").path("coachId").asLong(), id -> new LinkedHashSet<>())
                    .add(trainingPackage.path("sport").path("icon").asText());
        }
        return Json.list(mapper, backend.get("/coach/getAll"), "coach", Coach.class).stream()
                .filter(coach -> Json.matches(q, coach.coachName(), coach.email()))
                .filter(coach -> sport == null
                        || sport.isBlank()
                        || sportsByCoach.getOrDefault(coach.coachId(), Set.of()).contains(sport))
                .map(coach -> new Row(
                        coach,
                        sportsByCoach.getOrDefault(coach.coachId(), Set.of()).stream()
                                .map(SportTag::of)
                                .toList(),
                        WeeklyHours.workDays(availability(coach.coachId()))))
                .toList();
    }

    public Coach getById(Long coachId) {
        return Json.first(mapper, backend.get("/coach/getById/" + coachId), "coach", Coach.class);
    }

    public List<String> hoursOf(Long coachId) {
        return WeeklyHours.toText(availability(coachId));
    }

    // Saves the coach, then the week. Returns the coach id so the caller can reopen the form if the week is refused.
    public Long save(Coach form, List<String> hours) {
        List<Map<String, Object>> week = WeeklyHours.toRows(hours);
        Map<String, Object> body = Json.body(mapper, form, "coachId");
        Long coachId = form.coachId();
        if (coachId == null) {
            backend.post("/coach/add", body);
            coachId = idOfEmail(form.email());
        } else {
            backend.put("/coach/update/" + coachId, body);
        }
        try {
            backend.put("/coach/" + coachId + "/availability", week);
        } catch (BackendException e) {
            throw new WeekRejected(coachId, e.getMessage());
        }
        return coachId;
    }

    public void delete(Long coachId) {
        backend.delete("/coach/deleteById/" + coachId);
    }

    // The add endpoint answers with a Status only, so the new coach is found again by its unique email.
    private Long idOfEmail(String email) {
        String wanted = email.trim().toLowerCase();
        return Json.list(mapper, backend.get("/coach/getAll"), "coach", Coach.class).stream()
                .filter(coach -> coach.email().equalsIgnoreCase(wanted))
                .map(Coach::coachId)
                .findFirst()
                .orElseThrow();
    }

    private JsonNode availability(Long coachId) {
        return backend.get("/coach/" + coachId + "/availability").path("availability");
    }
}
