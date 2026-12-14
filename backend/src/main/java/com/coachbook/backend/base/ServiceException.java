package com.coachbook.backend.base;

public class ServiceException extends RuntimeException {

    public ServiceException(String message) {
        super(message);
    }
}
