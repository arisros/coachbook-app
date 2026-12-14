package com.coachbook.backend.master.coach;

import com.coachbook.backend.base.Status;
import com.coachbook.backend.master.venue.Venue;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/coach")
public class CoachController {

    @Autowired
    private CoachService coachService;

    @PostMapping("/add")
    public ResponseEntity<Status> addCoach(@RequestBody Coach coach) {
        coachService.saveCoach(coach);
        return ResponseEntity.ok(Status.success());
    }

    @GetMapping("/getAll")
    public ResponseEntity<CoachResponse> getAllCoach() {
        return ResponseEntity.ok(new CoachResponse(coachService.getAllCoach()));
    }

    @GetMapping("/getById/{coachId}")
    public ResponseEntity<CoachResponse> getCoachById(@PathVariable Long coachId) {
        return ResponseEntity.ok(new CoachResponse(List.of(coachService.getCoachById(coachId))));
    }

    @GetMapping("/nearest")
    public ResponseEntity<NearestCoachResponse> getNearestCoach(
            @RequestParam(required = false) Long venueId,
            @RequestParam(required = false) Double latitude,
            @RequestParam(required = false) Double longitude,
            @RequestParam(required = false) Long sportId,
            @RequestParam(required = false) Integer limit) {
        if (venueId == null && (latitude != null || longitude != null)) {
            return ResponseEntity.ok(
                    new NearestCoachResponse(null, coachService.getNearestCoach(latitude, longitude, sportId, limit)));
        }
        Venue venue = coachService.getNearestVenue(venueId);
        return ResponseEntity.ok(new NearestCoachResponse(venue, coachService.getNearestCoach(venue, sportId, limit)));
    }

    @PutMapping("/update/{coachId}")
    public ResponseEntity<Status> updateCoach(@PathVariable Long coachId, @RequestBody Coach coach) {
        coachService.updateCoach(coachId, coach);
        return ResponseEntity.ok(Status.success());
    }

    @DeleteMapping("/deleteById/{coachId}")
    public ResponseEntity<Status> deleteCoachById(@PathVariable Long coachId) {
        coachService.deleteCoachById(coachId);
        return ResponseEntity.ok(Status.success());
    }

    @GetMapping("/{coachId}/availability")
    public ResponseEntity<AvailabilityResponse> getAvailability(@PathVariable Long coachId) {
        return ResponseEntity.ok(new AvailabilityResponse(coachService.getAvailability(coachId)));
    }

    @PutMapping("/{coachId}/availability")
    public ResponseEntity<Status> replaceAvailability(
            @PathVariable Long coachId, @RequestBody List<CoachAvailability> availability) {
        coachService.replaceAvailability(coachId, availability);
        return ResponseEntity.ok(Status.success());
    }
}
