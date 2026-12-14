package com.coachbook.backend.auth;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Map;

// Signs tokens the same way the frontend and scripts/token.sh do, so tests go through the real decoder.
public final class TestTokens {

    public static final String SECRET = "test-secret-at-least-32-bytes-long!!";
    public static final String DEV_SECRET = "dev-only-secret-do-not-use-in-prod-32b";

    private TestTokens() {}

    public static String bearer(String role) {
        return "Bearer " + sign(SECRET, role, Map.of(), Instant.now(), Duration.ofMinutes(5), TokenRules.AUDIENCE);
    }

    public static String bearer(String role, Map<String, Object> claims) {
        return "Bearer " + sign(SECRET, role, claims, Instant.now(), Duration.ofMinutes(5), TokenRules.AUDIENCE);
    }

    public static String sign(
            String secret,
            String role,
            Map<String, Object> claims,
            Instant issuedAt,
            Duration lifetime,
            String audience) {
        JWTClaimsSet.Builder builder = new JWTClaimsSet.Builder()
                .issuer(TokenRules.ISSUER)
                .audience(audience)
                .subject("test:" + role)
                .issueTime(Date.from(issuedAt))
                .expirationTime(Date.from(issuedAt.plus(lifetime)));
        if (role != null) {
            builder.claim(TokenRules.ROLE_CLAIM, role);
        }
        claims.forEach(builder::claim);
        try {
            SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), builder.build());
            jwt.sign(new MACSigner(secret.getBytes(StandardCharsets.UTF_8)));
            return jwt.serialize();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
