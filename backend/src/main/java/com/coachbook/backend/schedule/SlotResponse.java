package com.coachbook.backend.schedule;

import com.coachbook.backend.base.Status;
import java.util.List;

public class SlotResponse {

    private Status status;
    private List<Slot> slot;

    public SlotResponse() {}

    public SlotResponse(List<Slot> slot) {
        this.status = Status.success();
        this.slot = slot;
    }

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
    }

    public List<Slot> getSlot() {
        return slot;
    }

    public void setSlot(List<Slot> slot) {
        this.slot = slot;
    }
}
