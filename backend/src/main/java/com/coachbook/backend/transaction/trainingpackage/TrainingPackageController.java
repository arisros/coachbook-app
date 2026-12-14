package com.coachbook.backend.transaction.trainingpackage;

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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/package")
public class TrainingPackageController {

    @Autowired
    private TrainingPackageService packageService;

    @PostMapping("/add")
    public ResponseEntity<Status> addPackage(@RequestBody TrainingPackage trainingPackage) {
        packageService.savePackage(trainingPackage);
        return ResponseEntity.ok(Status.success());
    }

    @GetMapping("/getAll")
    public ResponseEntity<TrainingPackageResponse> getAllPackage(
            @RequestParam(required = false) Long sportId, @RequestParam(defaultValue = "false") boolean activeOnly) {
        return ResponseEntity.ok(new TrainingPackageResponse(packageService.getAllPackage(sportId, activeOnly)));
    }

    @GetMapping("/getById/{packageId}")
    public ResponseEntity<TrainingPackageResponse> getPackageById(@PathVariable Long packageId) {
        return ResponseEntity.ok(new TrainingPackageResponse(List.of(packageService.getPackageById(packageId))));
    }

    @PutMapping("/update/{packageId}")
    public ResponseEntity<Status> updatePackage(
            @PathVariable Long packageId, @RequestBody TrainingPackage trainingPackage) {
        packageService.updatePackage(packageId, trainingPackage);
        return ResponseEntity.ok(Status.success());
    }

    @DeleteMapping("/deleteById/{packageId}")
    public ResponseEntity<Status> deletePackageById(@PathVariable Long packageId) {
        packageService.deletePackageById(packageId);
        return ResponseEntity.ok(Status.success());
    }
}
