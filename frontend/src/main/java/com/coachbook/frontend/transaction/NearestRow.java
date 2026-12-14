package com.coachbook.frontend.transaction;

import com.coachbook.frontend.master.Coach;

// A coach with the package whose venue is closest to the chosen venue, and how far that is.
public record NearestRow(Coach coach, TrainingPackage trainingPackage, double distanceKm) {}
