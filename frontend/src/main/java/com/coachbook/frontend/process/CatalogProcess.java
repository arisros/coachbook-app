package com.coachbook.frontend.process;

import com.coachbook.frontend.backend.BackendClient;
import com.coachbook.frontend.master.Coach;
import com.coachbook.frontend.master.Json;
import com.coachbook.frontend.master.Venue;
import com.coachbook.frontend.transaction.TrainingPackage;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;

// What the public pages show about the catalog, read from the backend as a visitor.
@Component
public class CatalogProcess {

    public record SportCard(Long sportId, String name, String icon, int packages, int coaches) {}

    private final BackendClient backend;
    private final ObjectMapper mapper;

    public CatalogProcess(BackendClient backend, ObjectMapper mapper) {
        this.backend = backend;
        this.mapper = mapper;
    }

    // Only sports a visitor can actually book: at least one active package.
    public List<TrainingPackage> packages(String sportIcon, String city, String sort) {
        Comparator<TrainingPackage> order = switch (sort == null ? "" : sort) {
            case "durasi" -> Comparator.comparing(TrainingPackage::durationMinutes);
            case "rating" ->
                Comparator.comparing((TrainingPackage p) ->
                                p.coach().rating() == null ? 0 : p.coach().rating())
                        .reversed();
            default -> Comparator.comparing(TrainingPackage::price);
        };
        return all().stream()
                .filter(p -> sportIcon == null
                        || sportIcon.isBlank()
                        || sportIcon.equals(p.sport().icon()))
                .filter(p ->
                        city == null || city.isBlank() || city.equals(p.venue().city()))
                .sorted(order)
                .toList();
    }

    public List<String> cities() {
        return all().stream()
                .map(p -> p.venue().city())
                .filter(city -> city != null && !city.isBlank())
                .distinct()
                .sorted()
                .toList();
    }

    public TrainingPackage packageById(Long packageId) {
        return Json.first(
                mapper, backend.get("/package/getById/" + packageId), "trainingPackage", TrainingPackage.class);
    }

    public Coach coachById(Long coachId) {
        return Json.first(mapper, backend.get("/coach/getById/" + coachId), "coach", Coach.class);
    }

    public Venue venueById(Long venueId) {
        return Json.first(mapper, backend.get("/venue/getById/" + venueId), "venue", Venue.class);
    }

    private List<TrainingPackage> all() {
        return Json.list(
                mapper, backend.get("/package/getAll?activeOnly=true"), "trainingPackage", TrainingPackage.class);
    }

    public List<SportCard> sportCards() {
        JsonNode sports = backend.get("/sport/getAll").path("sport");
        JsonNode packages = backend.get("/package/getAll?activeOnly=true").path("trainingPackage");
        List<SportCard> cards = new ArrayList<>();
        for (JsonNode sport : sports) {
            if (!sport.path("active").asBoolean(true)) {
                continue;
            }
            long sportId = sport.path("sportId").asLong();
            int count = 0;
            Set<Long> coaches = new HashSet<>();
            for (JsonNode trainingPackage : packages) {
                if (trainingPackage.path("sport").path("sportId").asLong() == sportId) {
                    count++;
                    coaches.add(trainingPackage.path("coach").path("coachId").asLong());
                }
            }
            if (count == 0) {
                continue;
            }
            cards.add(new SportCard(
                    sportId,
                    sport.path("sportName").asText(),
                    sport.path("icon").asText("skate"),
                    count,
                    coaches.size()));
        }
        return cards;
    }
}
