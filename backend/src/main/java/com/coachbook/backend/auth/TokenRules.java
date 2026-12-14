package com.coachbook.backend.auth;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtValidators;

public final class TokenRules {

    public static final String ISSUER = "coachbook-frontend";
    public static final String AUDIENCE = "coachbook-backend";
    public static final String ROLE_CLAIM = "role";
    public static final Duration MAX_LIFETIME = Duration.ofMinutes(10);

    private TokenRules() {}

    // Signature is checked by the decoder; these rules run after it on the claims.
    public static OAuth2TokenValidator<Jwt> validator() {
        return new DelegatingOAuth2TokenValidator<>(List.of(
                JwtValidators.createDefaultWithIssuer(ISSUER),
                TokenRules::checkAudience,
                TokenRules::checkLifetime,
                TokenRules::checkRole));
    }

    private static OAuth2TokenValidatorResult checkAudience(Jwt jwt) {
        List<String> audience = jwt.getAudience();
        return audience != null && audience.contains(AUDIENCE) ? ok() : fail("Token audience must be " + AUDIENCE);
    }

    private static OAuth2TokenValidatorResult checkLifetime(Jwt jwt) {
        Instant issuedAt = jwt.getIssuedAt();
        Instant expiresAt = jwt.getExpiresAt();
        if (issuedAt == null || expiresAt == null) {
            return fail("Token must have iat and exp");
        }
        return Duration.between(issuedAt, expiresAt).compareTo(MAX_LIFETIME) <= 0
                ? ok()
                : fail("Token lifetime must not exceed " + MAX_LIFETIME.toMinutes() + " minutes");
    }

    private static OAuth2TokenValidatorResult checkRole(Jwt jwt) {
        String role = jwt.getClaimAsString(ROLE_CLAIM);
        return role != null && !role.isBlank() ? ok() : fail("Token must have a role claim");
    }

    private static OAuth2TokenValidatorResult ok() {
        return OAuth2TokenValidatorResult.success();
    }

    private static OAuth2TokenValidatorResult fail(String description) {
        return OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", description, null));
    }
}
