package com.coachbook.frontend.backend;

import com.coachbook.frontend.FrontendProperties;
import com.coachbook.frontend.security.CoachbookPrincipal;
import com.coachbook.frontend.security.Identity;
import com.coachbook.frontend.security.JwtIssuer;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.time.Duration;
import java.util.Map;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

// The only door from the frontend to the backend: every call carries a fresh JWT built from the person in the session.
@Component
public class BackendClient {

    private final RestTemplate restTemplate;
    private final FrontendProperties properties;
    private final JwtIssuer jwtIssuer;
    private final ObjectMapper objectMapper;

    public BackendClient(
            RestTemplateBuilder builder,
            FrontendProperties properties,
            JwtIssuer jwtIssuer,
            ObjectMapper objectMapper) {
        this.restTemplate = builder.connectTimeout(Duration.ofSeconds(3))
                .readTimeout(Duration.ofSeconds(10))
                .build();
        this.properties = properties;
        this.jwtIssuer = jwtIssuer;
        this.objectMapper = objectMapper;
    }

    public JsonNode get(String path) {
        return call(HttpMethod.GET, path, null, currentToken());
    }

    public JsonNode post(String path, Object body) {
        return call(HttpMethod.POST, path, body, currentToken());
    }

    public JsonNode put(String path, Object body) {
        return call(HttpMethod.PUT, path, body, currentToken());
    }

    public JsonNode delete(String path) {
        return call(HttpMethod.DELETE, path, null, currentToken());
    }

    // Asks the backend who a Google login is in CoachBook (see backend AuthService).
    public Identity resolve(String email, String name, String mode) {
        JsonNode answer = call(
                HttpMethod.POST,
                "/auth/resolve",
                Map.of("email", email, "name", name == null ? "" : name, "mode", mode),
                jwtIssuer.forSystem());
        JsonNode identity = answer.path("identity");
        return new Identity(
                identity.path("role").asText(),
                identity.path("email").asText(),
                identity.path("name").asText(),
                identity.hasNonNull("customerId") ? identity.get("customerId").asLong() : null,
                identity.hasNonNull("coachId") ? identity.get("coachId").asLong() : null);
    }

    private String currentToken() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof CoachbookPrincipal user) {
            return jwtIssuer.forUser(user);
        }
        return jwtIssuer.forVisitor();
    }

    private JsonNode call(HttpMethod method, String path, Object body, String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        headers.setContentType(MediaType.APPLICATION_JSON);
        try {
            // The path is already encoded (see BackendPath); a URI object is sent as it is.
            URI uri = UriComponentsBuilder.fromUriString(properties.backendUrl() + path)
                    .build(true)
                    .toUri();
            JsonNode answer = restTemplate
                    .exchange(uri, method, new HttpEntity<>(body, headers), JsonNode.class)
                    .getBody();
            return answer == null ? objectMapper.createObjectNode() : answer;
        } catch (HttpStatusCodeException e) {
            throw new BackendException(e.getStatusCode().value(), messageOf(e));
        } catch (ResourceAccessException e) {
            throw new BackendException(503, "The backend cannot be reached");
        }
    }

    // Backend errors are always {"status": {"responseCode", "responseMessage"}}.
    private String messageOf(HttpStatusCodeException e) {
        try {
            String message = objectMapper
                    .readTree(e.getResponseBodyAsString())
                    .path("status")
                    .path("responseMessage")
                    .asText();
            return message.isEmpty()
                    ? "The backend answered " + e.getStatusCode().value()
                    : message;
        } catch (JsonProcessingException ignored) {
            return "The backend answered " + e.getStatusCode().value();
        }
    }
}
