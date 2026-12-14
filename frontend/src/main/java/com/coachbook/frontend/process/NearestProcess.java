package com.coachbook.frontend.process;

import com.coachbook.frontend.backend.BackendClient;
import com.coachbook.frontend.backend.BackendPath;
import com.coachbook.frontend.master.Coach;
import com.coachbook.frontend.master.Json;
import com.coachbook.frontend.master.Sport;
import com.coachbook.frontend.master.Venue;
import com.coachbook.frontend.transaction.NearestRow;
import com.coachbook.frontend.transaction.TrainingPackage;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class NearestProcess {

    public record Origin(String name, Double latitude, Double longitude) {}

    public record Result(Origin origin, List<NearestRow> rows) {}

    private static final int LIMIT = 8;
    private static final String VISITOR_LOCATION = "lokasi kamu";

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

    public Result nearestToVenue(Long venueId, Long sportId) {
        JsonNode answer =
                backend.get(BackendPath.of("/coach/nearest", "venueId", venueId, "sportId", sportId, "limit", LIMIT));
        Venue venue = mapper.convertValue(answer.path("venue"), Venue.class);
        return new Result(
                new Origin(venue.venueName(), venue.latitude(), venue.longitude()),
                Json.list(mapper, answer, "nearest", NearestRow.class));
    }

    public Result nearestToVisitor(Double latitude, Double longitude, Long sportId) {
        JsonNode answer = backend.get(BackendPath.of(
                "/coach/nearest", "latitude", latitude, "longitude", longitude, "sportId", sportId, "limit", LIMIT));
        return new Result(
                new Origin(VISITOR_LOCATION, latitude, longitude),
                Json.list(mapper, answer, "nearest", NearestRow.class));
    }

    // The same coaches the backend would rank, without a distance, for a visitor who shares no location.
    public Result available(Long sportId) {
        Map<Long, NearestRow> firstPerCoach = new LinkedHashMap<>();
        for (JsonNode node : backend.get("/package/getAll?activeOnly=true").path("trainingPackage")) {
            TrainingPackage trainingPackage = mapper.convertValue(node, TrainingPackage.class);
            boolean isBookable = node.path("coach").path("active").asBoolean(true)
                    && node.path("sport").path("active").asBoolean(true);
            boolean hasCoordinate = trainingPackage.venue() != null
                    && trainingPackage.venue().latitude() != null
                    && trainingPackage.venue().longitude() != null;
            boolean isWantedSport =
                    sportId == null || sportId.equals(trainingPackage.sport().sportId());
            if (isBookable && hasCoordinate && isWantedSport) {
                Coach coach = mapper.convertValue(node.path("coach"), Coach.class);
                firstPerCoach.putIfAbsent(coach.coachId(), new NearestRow(coach, trainingPackage, null));
            }
        }
        return new Result(null, firstPerCoach.values().stream().limit(LIMIT).toList());
    }
}
