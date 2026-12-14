package com.coachbook.backend.auth;

import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.coachbook.backend.master.customer.Customer;
import com.coachbook.backend.master.customer.CustomerController;
import com.coachbook.backend.master.customer.CustomerService;
import com.coachbook.backend.master.sport.SportController;
import com.coachbook.backend.master.sport.SportService;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@WebMvcTest({SportController.class, CustomerController.class, AuthController.class})
@Import({SecurityConfig.class, AuthErrorHandler.class})
@TestPropertySource(properties = "coachbook.jwt.secret=" + TestTokens.SECRET)
class SecurityTest {

    private static final String UNAUTHORIZED = "Missing, expired or invalid token";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private SportService sportService;

    @MockitoBean
    private CustomerService customerService;

    @MockitoBean
    private AuthService authService;

    @Test
    void testNoTokenIs401() throws Exception {
        mvc.perform(get("/sport/getAll"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status.responseMessage", startsWith(UNAUTHORIZED)));
        verifyNoInteractions(sportService);
    }

    @Test
    void testTokenSignedWithAnotherSecretIs401() throws Exception {
        String token = TestTokens.sign(
                "someone-else-secret-also-32-bytes!!!",
                Roles.ADMIN,
                Map.of(),
                Instant.now(),
                Duration.ofMinutes(5),
                TokenRules.AUDIENCE);

        call(get("/sport/getAll"), token).andExpect(status().isUnauthorized());
    }

    @Test
    void testPayloadChangedToAdminIs401() throws Exception {
        String customer = TestTokens.bearer(Roles.CUSTOMER).substring("Bearer ".length());
        String[] parts = customer.split("\\.");
        String adminPayload = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8)
                        .replace("\"CUSTOMER\"", "\"ADMIN\"")
                        .getBytes(StandardCharsets.UTF_8));
        String forged = parts[0] + "." + adminPayload + "." + parts[2];

        call(post("/sport/add").contentType(MediaType.APPLICATION_JSON).content("{}"), forged)
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(sportService);
    }

    @Test
    void testUnsignedTokenIs401() throws Exception {
        String header = base64("{\"alg\":\"none\"}");
        String payload = base64("{\"iss\":\"coachbook-frontend\",\"aud\":\"coachbook-backend\",\"role\":\"ADMIN\"}");

        call(get("/sport/getAll"), header + "." + payload + ".").andExpect(status().isUnauthorized());
    }

    @Test
    void testExpiredTokenIs401() throws Exception {
        String token = TestTokens.sign(
                TestTokens.SECRET,
                Roles.ADMIN,
                Map.of(),
                Instant.now().minus(Duration.ofMinutes(20)),
                Duration.ofMinutes(5),
                TokenRules.AUDIENCE);

        call(get("/sport/getAll"), token).andExpect(status().isUnauthorized());
    }

    @Test
    void testTokenLivingTooLongIs401() throws Exception {
        String token = TestTokens.sign(
                TestTokens.SECRET, Roles.ADMIN, Map.of(), Instant.now(), Duration.ofHours(1), TokenRules.AUDIENCE);

        call(get("/sport/getAll"), token)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status.responseMessage", startsWith(UNAUTHORIZED)));
    }

    @Test
    void testWrongAudienceIs401() throws Exception {
        String token = TestTokens.sign(
                TestTokens.SECRET, Roles.ADMIN, Map.of(), Instant.now(), Duration.ofMinutes(5), "another-api");

        call(get("/sport/getAll"), token).andExpect(status().isUnauthorized());
    }

    @Test
    void testTokenWithoutRoleIs401() throws Exception {
        String token = TestTokens.sign(
                TestTokens.SECRET, null, Map.of(), Instant.now(), Duration.ofMinutes(5), TokenRules.AUDIENCE);

        call(get("/sport/getAll"), token).andExpect(status().isUnauthorized());
    }

    @Test
    void testPublicMayReadCatalog() throws Exception {
        when(sportService.getAllSport()).thenReturn(List.of());

        mvc.perform(get("/sport/getAll").header(HttpHeaders.AUTHORIZATION, TestTokens.bearer(Roles.PUBLIC)))
                .andExpect(status().isOk());
    }

    @Test
    void testOnlySystemMayResolveAnIdentity() throws Exception {
        when(authService.resolve(any())).thenReturn(new Identity(Roles.CUSTOMER, "a@example.com", "A", 1L, null));
        String body = "{\"email\":\"a@example.com\",\"name\":\"A\",\"mode\":\"customer\"}";

        for (String role : List.of(Roles.ADMIN, Roles.CUSTOMER, Roles.COACH, Roles.PUBLIC)) {
            mvc.perform(post("/auth/resolve")
                            .header(HttpHeaders.AUTHORIZATION, TestTokens.bearer(role))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isForbidden());
        }
        mvc.perform(post("/auth/resolve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/auth/resolve")
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.bearer(Roles.SYSTEM))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.identity.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.identity.customerId").value(1));
    }

    @Test
    void testSystemTokenCannotReadAnythingElse() throws Exception {
        mvc.perform(get("/sport/getAll").header(HttpHeaders.AUTHORIZATION, TestTokens.bearer(Roles.SYSTEM)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/customer/getAll").header(HttpHeaders.AUTHORIZATION, TestTokens.bearer(Roles.SYSTEM)))
                .andExpect(status().isForbidden());
    }

    @Test
    void testPublicMayNotWrite() throws Exception {
        mvc.perform(post("/sport/add")
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.bearer(Roles.PUBLIC))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status.responseMessage").value("Your role is not allowed to do this"));
        verifyNoInteractions(sportService);
    }

    @Test
    void testCustomerMayNotListAllCustomers() throws Exception {
        mvc.perform(get("/customer/getAll").header(HttpHeaders.AUTHORIZATION, TestTokens.bearer(Roles.CUSTOMER)))
                .andExpect(status().isForbidden());
    }

    @Test
    void testCustomerMayReadOwnRecordOnly() throws Exception {
        String raka = TestTokens.bearer(Roles.CUSTOMER, Map.of("customerId", 1));
        when(customerService.getCustomerById(1L)).thenReturn(new Customer());

        mvc.perform(get("/customer/getById/1").header(HttpHeaders.AUTHORIZATION, raka))
                .andExpect(status().isOk());
        mvc.perform(get("/customer/getById/2").header(HttpHeaders.AUTHORIZATION, raka))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status.responseMessage").value("You can only access your own data"));
    }

    @Test
    void testCustomerSelfUpdateKeepsEmailAdminMayChangeIt() throws Exception {
        String body = "{\"customerName\":\"Raka\",\"email\":\"new@example.com\"}";

        mvc.perform(put("/customer/update/1")
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.bearer(Roles.CUSTOMER, Map.of("customerId", 1)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());
        verify(customerService).updateCustomer(eq(1L), any(), eq(true));

        mvc.perform(put("/customer/update/1")
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.bearer(Roles.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());
        verify(customerService).updateCustomer(eq(1L), any(), eq(false));
    }

    private ResultActions call(MockHttpServletRequestBuilder request, String token) throws Exception {
        return mvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    private static String base64(String json) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(json.getBytes(StandardCharsets.UTF_8));
    }
}
