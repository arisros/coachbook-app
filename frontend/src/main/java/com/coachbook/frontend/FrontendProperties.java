package com.coachbook.frontend;

import java.nio.charset.StandardCharsets;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("coachbook")
public record FrontendProperties(String backendUrl, String jwtSecret, Demo demo) {

    public record Demo(boolean enabled, String password, Long customerId, Long coachId) {}

    public FrontendProperties {
        if (jwtSecret == null || jwtSecret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("coachbook.jwt-secret (JWT_SECRET) must be at least 32 bytes");
        }
        if (demo == null) {
            demo = new Demo(false, null, null, null);
        }
    }
}
