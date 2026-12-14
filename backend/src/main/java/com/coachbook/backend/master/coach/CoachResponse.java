package com.coachbook.backend.master.coach;

import com.coachbook.backend.base.Status;
import java.util.List;

public class CoachResponse {

    private Status status;
    private List<Coach> coach;

    public CoachResponse() {}

    public CoachResponse(List<Coach> coach) {
        this.status = Status.success();
        this.coach = coach;
    }

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
    }

    public List<Coach> getCoach() {
        return coach;
    }

    public void setCoach(List<Coach> coach) {
        this.coach = coach;
    }
}
