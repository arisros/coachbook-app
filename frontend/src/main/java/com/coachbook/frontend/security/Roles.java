package com.coachbook.frontend.security;

public final class Roles {

    public static final String ADMIN = "ADMIN";
    public static final String COACH = "COACH";
    public static final String CUSTOMER = "CUSTOMER";
    public static final String PUBLIC = "PUBLIC";
    public static final String SYSTEM = "SYSTEM";

    private Roles() {}

    // Whether this role may open a path: each area belongs to one role, everything else is open.
    public static boolean mayOpen(String role, String path) {
        if (path.startsWith("/admin")) {
            return ADMIN.equals(role);
        }
        if (path.startsWith("/coach/")) {
            return COACH.equals(role);
        }
        if (path.startsWith("/me/")) {
            return CUSTOMER.equals(role);
        }
        return true;
    }

    public static String homeOf(String role) {
        return switch (role) {
            case ADMIN -> "/admin";
            case COACH -> "/coach/jadwal";
            default -> "/me/booking";
        };
    }
}
