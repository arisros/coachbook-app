package com.coachbook.frontend.security;

public final class Roles {

    public static final String ADMIN = "ADMIN";
    public static final String COACH = "COACH";
    public static final String CUSTOMER = "CUSTOMER";
    public static final String PUBLIC = "PUBLIC";
    public static final String SYSTEM = "SYSTEM";

    private Roles() {}

    public static String homeOf(String role) {
        return switch (role) {
            case ADMIN -> "/admin";
            case COACH -> "/coach/jadwal";
            default -> "/me/booking";
        };
    }
}
