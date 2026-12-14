package com.coachbook.frontend.backend;

public class BackendException extends RuntimeException {

    private final int httpStatus;

    public BackendException(int httpStatus, String message) {
        super(message);
        this.httpStatus = httpStatus;
    }

    public int httpStatus() {
        return httpStatus;
    }

    public boolean isUnreachable() {
        return httpStatus == 503;
    }
}
