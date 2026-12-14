package com.coachbook.backend.master.coach;

import com.coachbook.backend.base.Status;
import com.coachbook.backend.master.venue.Venue;
import java.util.List;

public class NearestCoachResponse {

    private Status status;
    private Venue venue;
    private List<NearestCoach> nearest;

    public NearestCoachResponse() {}

    // The chosen venue comes back too, so the map can put its marker in the middle.
    public NearestCoachResponse(Venue venue, List<NearestCoach> nearest) {
        this.status = Status.success();
        this.venue = venue;
        this.nearest = nearest;
    }

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
    }

    public Venue getVenue() {
        return venue;
    }

    public void setVenue(Venue venue) {
        this.venue = venue;
    }

    public List<NearestCoach> getNearest() {
        return nearest;
    }

    public void setNearest(List<NearestCoach> nearest) {
        this.nearest = nearest;
    }
}
