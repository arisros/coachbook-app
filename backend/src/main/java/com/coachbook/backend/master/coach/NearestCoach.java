package com.coachbook.backend.master.coach;

import com.coachbook.backend.transaction.trainingpackage.TrainingPackage;

// One row per coach: the coach's active package whose venue is closest to the chosen venue.
public record NearestCoach(Coach coach, TrainingPackage trainingPackage, double distanceKm) {}
