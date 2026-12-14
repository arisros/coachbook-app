package com.coachbook.backend.auth;

import com.coachbook.backend.base.Status;

public class AuthResponse {

    private Status status;
    private Identity identity;

    public AuthResponse() {}

    public AuthResponse(Identity identity) {
        this.status = Status.success();
        this.identity = identity;
    }

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
    }

    public Identity getIdentity() {
        return identity;
    }

    public void setIdentity(Identity identity) {
        this.identity = identity;
    }
}
