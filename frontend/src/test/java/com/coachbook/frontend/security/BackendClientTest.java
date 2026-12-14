package com.coachbook.frontend.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.coachbook.frontend.FrontendProperties;
import com.coachbook.frontend.backend.BackendClient;
import com.coachbook.frontend.backend.BackendException;
import com.coachbook.frontend.backend.BackendPath;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.ZoneId;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

// Talks to a tiny real HTTP server instead of the backend, so headers and error mapping are checked on the wire.
class BackendClientTest {

    private HttpServer server;
    private final AtomicReference<String> authorization = new AtomicReference<>();
    private final AtomicReference<String> requestUri = new AtomicReference<>();
    private int status = 200;
    private String answer = "{}";
    private BackendClient client;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            requestUri.set(exchange.getRequestURI().getRawPath() + "?"
                    + exchange.getRequestURI().getRawQuery());
            byte[] body = answer.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        client = clientFor("http://127.0.0.1:" + server.getAddress().getPort());
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
        SecurityContextHolder.clearContext();
    }

    private static BackendClient clientFor(String url) {
        FrontendProperties properties = new FrontendProperties(url, JwtIssuerTest.SECRET, null);
        return new BackendClient(
                new RestTemplateBuilder(),
                properties,
                new JwtIssuer(properties, Clock.system(ZoneId.of("Asia/Jakarta"))),
                new ObjectMapper());
    }

    private Jwt sentToken() {
        String header = authorization.get();
        assertTrue(header.startsWith("Bearer "));
        return TestJwt.decode(header.substring("Bearer ".length()), JwtIssuerTest.SECRET);
    }

    @Test
    void testVisitorCallsAsPublic() {
        client.get("/sport/getAll");

        assertEquals("PUBLIC", sentToken().getClaimAsString("role"));
    }

    @Test
    void testLoggedInPersonCallsWithTheirOwnRoleAndId() {
        DemoUser raka = new DemoUser(new Identity(Roles.CUSTOMER, "raka@example.com", "Raka", 1L, null), "{noop}x");
        SecurityContextHolder.getContext()
                .setAuthentication(
                        UsernamePasswordAuthenticationToken.authenticated(raka, null, raka.getAuthorities()));

        client.get("/booking/getAll");

        Jwt jwt = sentToken();
        assertEquals("CUSTOMER", jwt.getClaimAsString("role"));
        assertEquals(1L, ((Number) jwt.getClaim("customerId")).longValue());
    }

    @Test
    void testResolveSignsAsSystemAndReadsTheIdentity() {
        answer = "{\"status\":{\"responseCode\":200},\"identity\":{\"role\":\"COACH\",\"email\":\"made@example.com\","
                + "\"name\":\"Coach Made\",\"coachId\":1}}";

        Identity identity = client.resolve("made@example.com", "Made", "coach");

        assertEquals("SYSTEM", sentToken().getClaimAsString("role"));
        assertEquals(new Identity("COACH", "made@example.com", "Coach Made", null, 1L), identity);
    }

    @Test
    void testAnEncodedPathIsNotEncodedAgain() {
        String path = BackendPath.of("/booking/updateStatus/5", "status", "CANCELLED", "reason", "a & b%", "gone", " ");

        client.put(path, null);

        assertEquals("/booking/updateStatus/5?status=CANCELLED&reason=a%20%26%20b%25", requestUri.get());
    }

    @Test
    void testBackendErrorKeepsItsMessage() {
        status = 400;
        answer = "{\"status\":{\"responseCode\":400,\"responseMessage\":\"Field mode must be customer or coach\"}}";

        BackendException e = assertThrows(BackendException.class, () -> client.get("/x"));

        assertEquals(400, e.httpStatus());
        assertEquals("Field mode must be customer or coach", e.getMessage());
    }

    @Test
    void testBackendThatIsDownIs503() {
        server.stop(0);

        BackendException e = assertThrows(BackendException.class, () -> client.get("/x"));

        assertTrue(e.isUnreachable());
    }
}
