package com.coachbook.frontend.security;

import com.coachbook.frontend.FrontendProperties;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import org.springframework.stereotype.Component;

// Signs the token for every call to the backend: HS256 with the secret shared with the backend, valid 5 minutes.
@Component
public class JwtIssuer {

    public static final String ISSUER = "coachbook-frontend";
    public static final String AUDIENCE = "coachbook-backend";
    static final Duration LIFETIME = Duration.ofMinutes(5);

    private final byte[] secret;
    private final Clock clock;

    public JwtIssuer(FrontendProperties properties, Clock clock) {
        this.secret = properties.jwtSecret().getBytes(StandardCharsets.UTF_8);
        this.clock = clock;
    }

    public String forUser(CoachbookPrincipal user) {
        return sign(user.role(), user.email(), user.customerId(), user.coachId());
    }

    public String forVisitor() {
        return sign(Roles.PUBLIC, "visitor", null, null);
    }

    // Only for POST /auth/resolve, right after Google has confirmed an email and before the role is known.
    public String forSystem() {
        return sign(Roles.SYSTEM, "frontend", null, null);
    }

    private String sign(String role, String subject, Long customerId, Long coachId) {
        Instant now = clock.instant();
        JWTClaimsSet.Builder claims = new JWTClaimsSet.Builder()
                .issuer(ISSUER)
                .audience(AUDIENCE)
                .subject(subject)
                .claim("role", role)
                .issueTime(Date.from(now))
                .expirationTime(Date.from(now.plus(LIFETIME)));
        if (customerId != null) {
            claims.claim("customerId", customerId);
        }
        if (coachId != null) {
            claims.claim("coachId", coachId);
        }
        try {
            SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims.build());
            jwt.sign(new MACSigner(secret));
            return jwt.serialize();
        } catch (JOSEException e) {
            throw new IllegalStateException("Cannot sign the token", e);
        }
    }
}
