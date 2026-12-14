package com.coachbook.backend.schedule;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalTime;

public record Slot(
        @JsonFormat(pattern = "HH:mm") LocalTime startTime,
        @JsonFormat(pattern = "HH:mm") LocalTime endTime,
        boolean available,
        String reason) {}
