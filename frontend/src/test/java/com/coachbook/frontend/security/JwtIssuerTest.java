package com.coachbook.frontend.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.coachbook.frontend.FrontendProperties;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;

class JwtIssuerTest {

    static final String SECRET = "test-secret-at-least-32-bytes-long!!";
    private static final Instant NOW = Instant.parse("2026-12-15T03:00:00Z");

    private final JwtIssuer issuer = new JwtIssuer(
            new FrontendProperties("http://backend", SECRET, null), Clock.fixed(NOW, ZoneId.of("Asia/Jakarta")));

    private static Jwt decode(String token, String secret) {
        return TestJwt.decode(token, secret);
    }

    @Test
    void testCustomerTokenCarriesRoleAndId() {
        Jwt jwt = decode(
                issuer.forUser(
                        new DemoUser(new Identity(Roles.CUSTOMER, "raka@example.com", "Raka", 1L, null), "{noop}x")),
                SECRET);

        assertEquals(JwtIssuer.ISSUER, jwt.getClaimAsString("iss"));
        assertEquals(java.util.List.of(JwtIssuer.AUDIENCE), jwt.getAudience());
        assertEquals("raka@example.com", jwt.getSubject());
        assertEquals("CUSTOMER", jwt.getClaimAsString("role"));
        assertEquals(1L, ((Number) jwt.getClaim("customerId")).longValue());
        assertFalse(jwt.getClaims().containsKey("coachId"));
    }

    @Test
    void testTokenLivesFiveMinutes() {
        Jwt jwt = decode(issuer.forVisitor(), SECRET);

        assertEquals(NOW, jwt.getIssuedAt());
        assertEquals(Duration.ofMinutes(5), Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt()));
        assertEquals("PUBLIC", jwt.getClaimAsString("role"));
    }

    @Test
    void testSystemTokenForResolve() {
        assertEquals("SYSTEM", decode(issuer.forSystem(), SECRET).getClaimAsString("role"));
    }

    @Test
    void testOnlyTheSecretHolderCanVerifyIt() {
        String token = issuer.forVisitor();

        assertThrows(JwtException.class, () -> decode(token, "another-secret-another-secret-123456"));
    }

    @Test
    void testShortSecretIsRefused() {
        assertThrows(IllegalStateException.class, () -> new FrontendProperties("http://backend", "too-short", null));
    }
}
