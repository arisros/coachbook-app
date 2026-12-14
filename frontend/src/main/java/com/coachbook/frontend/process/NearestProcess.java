package com.coachbook.frontend.process;

import com.coachbook.frontend.backend.BackendClient;
import com.coachbook.frontend.backend.BackendPath;
import com.coachbook.frontend.master.Json;
import com.coachbook.frontend.master.Sport;
import com.coachbook.frontend.master.Venue;
import com.coachbook.frontend.transaction.NearestRow;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class NearestProcess {

    public record Result(Venue venue, List<NearestRow> rows) {}

    private static final int LIMIT = 8;

    private final BackendClient backend;
    private final ObjectMapper mapper;

    public NearestProcess(BackendClient backend, ObjectMapper mapper) {
        this.backend = backend;
        this.mapper = mapper;
    }

    // Only venues with a coordinate can be the starting point.
    public List<Venue> startingPoints() {
        return Json.list(mapper, backend.get("/venue/getAll"), "venue", Venue.class).stream()
                .filter(Venue::hasCoordinate)
                .toList();
    }

    public List<Sport> sports() {
        return Json.list(mapper, backend.get("/sport/getAll"), "sport", Sport.class).stream()
                .filter(Sport::active)
                .toList();
    }

    public Result nearest(Long venueId, Long sportId) {
        JsonNode answer =
                backend.get(BackendPath.of("/coach/nearest", "venueId", venueId, "sportId", sportId, "limit", LIMIT));
        return new Result(
                mapper.convertValue(answer.path("venue"), Venue.class),
                Json.list(mapper, answer, "nearest", NearestRow.class));
    }
}
