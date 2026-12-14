package com.coachbook.backend.master.venue;

import com.coachbook.backend.base.Status;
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
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/venue")
public class VenueController {

    @Autowired
    private VenueService venueService;

    @PostMapping("/add")
    public ResponseEntity<Status> addVenue(@RequestBody Venue venue) {
        venueService.saveVenue(venue);
        return ResponseEntity.ok(Status.success());
    }

    @GetMapping("/getAll")
    public ResponseEntity<VenueResponse> getAllVenue() {
        return ResponseEntity.ok(new VenueResponse(venueService.getAllVenue()));
    }

    @GetMapping("/getById/{venueId}")
    public ResponseEntity<VenueResponse> getVenueById(@PathVariable Long venueId) {
        return ResponseEntity.ok(new VenueResponse(List.of(venueService.getVenueById(venueId))));
    }

    @PutMapping("/update/{venueId}")
    public ResponseEntity<Status> updateVenue(@PathVariable Long venueId, @RequestBody Venue venue) {
        venueService.updateVenue(venueId, venue);
        return ResponseEntity.ok(Status.success());
    }

    @DeleteMapping("/deleteById/{venueId}")
    public ResponseEntity<Status> deleteVenueById(@PathVariable Long venueId) {
        venueService.deleteVenueById(venueId);
        return ResponseEntity.ok(Status.success());
    }
}
