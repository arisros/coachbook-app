package com.coachbook.frontend.security;

// Who is logged in, whether they came through Google or the demo form; the JWT sent to the backend is built from it.
public interface CoachbookPrincipal {

    String role();

    String email();

    String displayName();

    Long customerId();

    Long coachId();

    default String initials() {
        String name = displayName() == null || displayName().isBlank()
                ? email()
                : displayName().trim();
        String[] words = name.split("[\\s@._-]+");
        String first = words[0].substring(0, 1);
        String second = words.length > 1 ? words[1].substring(0, 1) : "";
        return (first + second).toUpperCase();
    }
}
