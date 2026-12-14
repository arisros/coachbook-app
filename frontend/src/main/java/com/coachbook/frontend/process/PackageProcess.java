package com.coachbook.frontend.process;

import com.coachbook.frontend.backend.BackendClient;
import com.coachbook.frontend.master.Coach;
import com.coachbook.frontend.master.Json;
import com.coachbook.frontend.master.Sport;
import com.coachbook.frontend.master.Venue;
import com.coachbook.frontend.transaction.PackageForm;
import com.coachbook.frontend.transaction.TrainingPackage;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class PackageProcess {

    private final BackendClient backend;
    private final ObjectMapper mapper;

    public PackageProcess(BackendClient backend, ObjectMapper mapper) {
        this.backend = backend;
        this.mapper = mapper;
    }

    public List<TrainingPackage> getAll(String q, String sportIcon) {
        return Json.list(mapper, backend.get("/package/getAll"), "trainingPackage", TrainingPackage.class).stream()
                .filter(p -> Json.matches(
                        q, p.packageName(), p.packageNumber(), p.coach().coachName()))
                .filter(p -> sportIcon == null
                        || sportIcon.isBlank()
                        || sportIcon.equals(p.sport().icon()))
                .toList();
    }

    public TrainingPackage getById(Long packageId) {
        return Json.first(
                mapper, backend.get("/package/getById/" + packageId), "trainingPackage", TrainingPackage.class);
    }

    public List<Coach> coaches() {
        return Json.list(mapper, backend.get("/coach/getAll"), "coach", Coach.class);
    }

    public List<Sport> sports() {
        return Json.list(mapper, backend.get("/sport/getAll"), "sport", Sport.class);
    }

    public List<Venue> venues() {
        return Json.list(mapper, backend.get("/venue/getAll"), "venue", Venue.class);
    }

    // The pickers send ids; the backend replaces them with the stored coach, sport and venue.
    public void save(PackageForm form) {
        requirePicked(form.coachId(), "coach");
        requirePicked(form.sportId(), "olahraga");
        requirePicked(form.venueId(), "lapangan");
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("coach", Map.of("coachId", form.coachId()));
        body.put("sport", Map.of("sportId", form.sportId()));
        body.put("venue", Map.of("venueId", form.venueId()));
        body.put(
                "packageName",
                form.packageName() == null ? null : form.packageName().trim());
        body.put("durationMinutes", form.durationMinutes());
        body.put("maxParticipants", form.maxParticipants());
        body.put("price", form.price());
        body.put("active", form.active());
        if (form.packageId() == null) {
            backend.post("/package/add", body);
        } else {
            backend.put("/package/update/" + form.packageId(), body);
        }
    }

    public void delete(Long packageId) {
        backend.delete("/package/deleteById/" + packageId);
    }

    private static void requirePicked(Long id, String what) {
        if (id == null) {
            throw new IllegalArgumentException("Pilih " + what + " dari daftar yang muncul saat mengetik");
        }
    }
}
