package com.coachbook.frontend.web;

import com.coachbook.frontend.backend.BackendException;
import com.coachbook.frontend.master.Venue;
import com.coachbook.frontend.process.NearestProcess;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

// Coaches ordered by how far their package venue is from a venue the visitor picks. Open to everyone.
@Controller
public class NearestController {

    private final NearestProcess nearestProcess;
    private final ObjectMapper mapper;

    public NearestController(NearestProcess nearestProcess, ObjectMapper mapper) {
        this.nearestProcess = nearestProcess;
        this.mapper = mapper;
    }

    @GetMapping("/coach-terdekat")
    public String nearest(
            @RequestParam(required = false) Long venueId,
            @RequestParam(required = false) String venueLabel,
            @RequestParam(required = false) Long sportId,
            Model model) {
        model.addAttribute("page", "nearest");
        model.addAttribute("venueId", venueId);
        model.addAttribute("venueLabel", venueLabel);
        model.addAttribute("sportId", sportId);
        try {
            List<Venue> venues = nearestProcess.startingPoints();
            model.addAttribute(
                    "venues",
                    venues.stream()
                            .map(v -> new PickerOption(v.venueId(), v.venueName() + ", " + v.city()))
                            .toList());
            model.addAttribute("sports", nearestProcess.sports());
            if (venueId != null) {
                var result = nearestProcess.nearest(venueId, sportId);
                model.addAttribute("origin", result.venue());
                model.addAttribute("rows", result.rows());
                model.addAttribute("mapJson", mapJson(result));
            }
        } catch (BackendException e) {
            model.addAttribute("error", e.getMessage());
        }
        return "coach-terdekat";
    }

    // The points for the map: the starting venue first, then one numbered pin per coach.
    private String mapJson(NearestProcess.Result result) {
        List<Map<String, Object>> points = new ArrayList<>();
        points.add(point(
                "origin",
                result.venue().venueName(),
                "titik awal",
                result.venue().latitude(),
                result.venue().longitude(),
                0));
        int rank = 1;
        for (var row : result.rows()) {
            var venue = row.trainingPackage().venue();
            points.add(point(
                    "coach",
                    row.coach().coachName(),
                    row.trainingPackage().packageName() + ", " + venue.venueName(),
                    venue.latitude(),
                    venue.longitude(),
                    rank++));
        }
        try {
            return mapper.writeValueAsString(points);
        } catch (JsonProcessingException e) {
            return "[]";
        }
    }

    private static Map<String, Object> point(
            String kind, String title, String detail, Double latitude, Double longitude, int rank) {
        Map<String, Object> point = new LinkedHashMap<>();
        point.put("kind", kind);
        point.put("title", title);
        point.put("detail", detail);
        point.put("lat", latitude);
        point.put("lng", longitude);
        point.put("rank", rank);
        return point;
    }
}
