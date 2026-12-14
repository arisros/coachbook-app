package com.coachbook.backend.transaction.trainingpackage;

import com.coachbook.backend.base.Status;
import java.util.List;

public class TrainingPackageResponse {

    private Status status;
    private List<TrainingPackage> trainingPackage;

    public TrainingPackageResponse() {}

    public TrainingPackageResponse(List<TrainingPackage> trainingPackage) {
        this.status = Status.success();
        this.trainingPackage = trainingPackage;
    }

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
    }

    public List<TrainingPackage> getTrainingPackage() {
        return trainingPackage;
    }

    public void setTrainingPackage(List<TrainingPackage> trainingPackage) {
        this.trainingPackage = trainingPackage;
    }
}
