package com.coachbook.frontend.process;

import com.coachbook.frontend.backend.BackendClient;
import com.coachbook.frontend.master.Json;
import com.coachbook.frontend.master.Sport;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class SportProcess {

    public record Row(Sport sport, int packages) {}

    private final BackendClient backend;
    private final ObjectMapper mapper;

    public SportProcess(BackendClient backend, ObjectMapper mapper) {
        this.backend = backend;
        this.mapper = mapper;
    }

    public List<Row> getAll(String q) {
        Map<Long, Integer> packages = new HashMap<>();
        for (JsonNode trainingPackage : backend.get("/package/getAll").path("trainingPackage")) {
            packages.merge(trainingPackage.path("sport").path("sportId").asLong(), 1, Integer::sum);
        }
        return Json.list(mapper, backend.get("/sport/getAll"), "sport", Sport.class).stream()
                .filter(sport -> Json.matches(q, sport.sportName(), sport.category(), sport.description()))
                .map(sport -> new Row(sport, packages.getOrDefault(sport.sportId(), 0)))
                .toList();
    }

    public Sport getById(Long sportId) {
        return Json.first(mapper, backend.get("/sport/getById/" + sportId), "sport", Sport.class);
    }

    public void save(Sport form) {
        Map<String, Object> body = Json.body(mapper, form, "sportId");
        if (form.sportId() == null) {
            backend.post("/sport/add", body);
        } else {
            backend.put("/sport/update/" + form.sportId(), body);
        }
    }

    public void delete(Long sportId) {
        backend.delete("/sport/deleteById/" + sportId);
    }
}
