package com.coachbook.backend.auth;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("coachbook.auth")
public record AuthProperties(List<String> adminEmails) {

    public AuthProperties {
        adminEmails = adminEmails == null
                ? List.of()
                : adminEmails.stream()
                        .map(email -> email.trim().toLowerCase())
                        .filter(email -> !email.isEmpty())
                        .toList();
    }

    public boolean isAdmin(String email) {
        return email != null && adminEmails.contains(email.trim().toLowerCase());
    }
}
