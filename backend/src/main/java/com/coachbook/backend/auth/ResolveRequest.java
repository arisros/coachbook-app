package com.coachbook.backend.auth;

public record ResolveRequest(String email, String name, String mode) {

    public static final String MODE_CUSTOMER = "customer";
    public static final String MODE_COACH = "coach";
}
