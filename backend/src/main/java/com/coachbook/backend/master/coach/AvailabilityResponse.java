package com.coachbook.backend.master.coach;

import com.coachbook.backend.base.Status;
import java.util.List;

public class AvailabilityResponse {

    private Status status;
    private List<CoachAvailability> availability;

    public AvailabilityResponse() {}

    public AvailabilityResponse(List<CoachAvailability> availability) {
        this.status = Status.success();
        this.availability = availability;
    }

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
    }

    public List<CoachAvailability> getAvailability() {
        return availability;
    }

    public void setAvailability(List<CoachAvailability> availability) {
        this.availability = availability;
    }
}
