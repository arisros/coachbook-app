package com.coachbook.frontend.process;

import com.coachbook.frontend.backend.BackendClient;
import com.coachbook.frontend.master.Json;
import com.coachbook.frontend.master.SportTag;
import com.coachbook.frontend.master.Venue;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.springframework.stereotype.Component;

@Component
public class VenueProcess {

    public record Row(Venue venue, List<SportTag> sports) {}

    private final BackendClient backend;
    private final ObjectMapper mapper;

    public VenueProcess(BackendClient backend, ObjectMapper mapper) {
        this.backend = backend;
        this.mapper = mapper;
    }

    public List<Row> getAll(String q, String city) {
        Map<Long, Set<String>> sportsByVenue = new TreeMap<>();
        for (JsonNode trainingPackage : backend.get("/package/getAll").path("trainingPackage")) {
            sportsByVenue
                    .computeIfAbsent(
                            trainingPackage.path("venue").path("venueId").asLong(), id -> new LinkedHashSet<>())
                    .add(trainingPackage.path("sport").path("icon").asText());
        }
        return all().stream()
                .filter(venue -> Json.matches(q, venue.venueName(), venue.address(), venue.city()))
                .filter(venue -> city == null || city.isBlank() || city.equals(venue.city()))
                .map(venue -> new Row(
                        venue,
                        sportsByVenue.getOrDefault(venue.venueId(), Set.of()).stream()
                                .map(SportTag::of)
                                .toList()))
                .toList();
    }

    public List<String> cities() {
        return all().stream().map(Venue::city).distinct().sorted().toList();
    }

    public Venue getById(Long venueId) {
        return Json.first(mapper, backend.get("/venue/getById/" + venueId), "venue", Venue.class);
    }

    public void save(Venue form) {
        Map<String, Object> body = Json.body(mapper, form, "venueId");
        if (form.venueId() == null) {
            backend.post("/venue/add", body);
        } else {
            backend.put("/venue/update/" + form.venueId(), body);
        }
    }

    public void delete(Long venueId) {
        backend.delete("/venue/deleteById/" + venueId);
    }

    private List<Venue> all() {
        return Json.list(mapper, backend.get("/venue/getAll"), "venue", Venue.class);
    }
}
