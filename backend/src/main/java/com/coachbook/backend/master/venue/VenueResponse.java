package com.coachbook.backend.master.venue;

import com.coachbook.backend.base.Status;
import java.util.List;

public class VenueResponse {

    private Status status;
    private List<Venue> venue;

    public VenueResponse() {}

    public VenueResponse(List<Venue> venue) {
        this.status = Status.success();
        this.venue = venue;
    }

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
    }

    public List<Venue> getVenue() {
        return venue;
    }

    public void setVenue(List<Venue> venue) {
        this.venue = venue;
    }
}
