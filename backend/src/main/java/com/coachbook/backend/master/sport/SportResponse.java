package com.coachbook.backend.master.sport;

import com.coachbook.backend.base.Status;
import java.util.List;

public class SportResponse {

    private Status status;
    private List<Sport> sport;

    public SportResponse() {}

    public SportResponse(List<Sport> sport) {
        this.status = Status.success();
        this.sport = sport;
    }

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
    }

    public List<Sport> getSport() {
        return sport;
    }

    public void setSport(List<Sport> sport) {
        this.sport = sport;
    }
}
