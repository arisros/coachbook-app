package com.coachbook.frontend.transaction;

import com.coachbook.frontend.master.Coach;

// A coach with the package whose venue is closest to the starting point. The distance is null without a starting point.
public record NearestRow(Coach coach, TrainingPackage trainingPackage, Double distanceKm) {}
