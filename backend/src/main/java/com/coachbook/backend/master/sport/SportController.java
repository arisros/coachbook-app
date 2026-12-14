package com.coachbook.backend.master.sport;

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
@RequestMapping("/sport")
public class SportController {

    @Autowired
    private SportService sportService;

    @PostMapping("/add")
    public ResponseEntity<Status> addSport(@RequestBody Sport sport) {
        sportService.saveSport(sport);
        return ResponseEntity.ok(Status.success());
    }

    @GetMapping("/getAll")
    public ResponseEntity<SportResponse> getAllSport() {
        return ResponseEntity.ok(new SportResponse(sportService.getAllSport()));
    }

    @GetMapping("/getById/{sportId}")
    public ResponseEntity<SportResponse> getSportById(@PathVariable Long sportId) {
        return ResponseEntity.ok(new SportResponse(List.of(sportService.getSportById(sportId))));
    }

    @PutMapping("/update/{sportId}")
    public ResponseEntity<Status> updateSport(@PathVariable Long sportId, @RequestBody Sport sport) {
        sportService.updateSport(sportId, sport);
        return ResponseEntity.ok(Status.success());
    }

    @DeleteMapping("/deleteById/{sportId}")
    public ResponseEntity<Status> deleteSportById(@PathVariable Long sportId) {
        sportService.deleteSportById(sportId);
        return ResponseEntity.ok(Status.success());
    }
}
