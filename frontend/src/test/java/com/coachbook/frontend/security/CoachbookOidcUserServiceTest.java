package com.coachbook.frontend.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.coachbook.frontend.backend.BackendClient;
import com.coachbook.frontend.backend.BackendException;
import jakarta.servlet.http.HttpSession;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

class CoachbookOidcUserServiceTest {

    private BackendClient backend;
    private OAuth2UserService<OidcUserRequest, OidcUser> google;
    private CoachbookOidcUserService service;
    private MockHttpServletRequest request;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        backend = mock(BackendClient.class);
        google = mock(OAuth2UserService.class);
        service = new CoachbookOidcUserService(backend, google);
        request = new MockHttpServletRequest();
        request.getSession();
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void testCustomerModeGivesTheResolvedIdentity() {
        LoginSession.chooseMode(request, "customer");
        googleReturns("raka@example.com", true);
        when(backend.resolve("raka@example.com", "Raka P", "customer"))
                .thenReturn(new Identity(Roles.CUSTOMER, "raka@example.com", "Raka Pratama", 1L, null));

        OidcUser user = service.loadUser(mock(OidcUserRequest.class));

        GoogleUser googleUser = assertInstanceOf(GoogleUser.class, user);
        assertEquals("CUSTOMER", googleUser.role());
        assertEquals(1L, googleUser.customerId());
        assertEquals("Raka Pratama", googleUser.displayName());
        assertEquals(
                "ROLE_CUSTOMER", googleUser.getAuthorities().iterator().next().getAuthority());
    }

    @Test
    void testModeIsReadOnceAndDefaultsToCustomer() {
        LoginSession.chooseMode(request, "coach");
        googleReturns("made@example.com", true);
        when(backend.resolve(any(), any(), any()))
                .thenReturn(new Identity(Roles.COACH, "made@example.com", "Made", null, 1L));

        service.loadUser(mock(OidcUserRequest.class));
        service.loadUser(mock(OidcUserRequest.class));

        verify(backend).resolve("made@example.com", "Raka P", "coach");
        verify(backend).resolve("made@example.com", "Raka P", "customer");
    }

    @Test
    void testUnregisteredCoachIsRefusedWithAReasonForTheLoginPage() {
        LoginSession.chooseMode(request, "coach");
        googleReturns("raka@example.com", true);
        when(backend.resolve(any(), any(), any()))
                .thenThrow(new BackendException(400, "Email raka@example.com is not registered as a coach"));

        assertThrows(OAuth2AuthenticationException.class, () -> service.loadUser(mock(OidcUserRequest.class)));

        LoginSession.Failure failure = LoginSession.takeFailure(request);
        assertEquals("coach", failure.mode());
        assertEquals(
                "Email raka@example.com belum bisa masuk sebagai coach. "
                        + "Email raka@example.com is not registered as a coach",
                failure.message());
    }

    @Test
    void testUnverifiedGoogleEmailNeverReachesTheBackend() {
        googleReturns("raka@example.com", false);

        assertThrows(OAuth2AuthenticationException.class, () -> service.loadUser(mock(OidcUserRequest.class)));

        verify(backend, never()).resolve(any(), any(), any());
        assertEquals(
                "Email Google ini belum terverifikasi, jadi belum bisa dipakai masuk.",
                LoginSession.takeFailure(request).message());
    }

    @Test
    void testBackendDownGivesAFriendlyMessage() {
        googleReturns("raka@example.com", true);
        when(backend.resolve(any(), any(), any()))
                .thenThrow(new BackendException(503, "The backend cannot be reached"));

        assertThrows(OAuth2AuthenticationException.class, () -> service.loadUser(mock(OidcUserRequest.class)));

        assertEquals(
                "CoachBook sedang tidak bisa dihubungi. Coba lagi sebentar lagi.",
                LoginSession.takeFailure(request).message());
    }

    @Test
    void testFailureIsShownOnce() {
        LoginSession.fail(request, "gagal", "coach");

        assertEquals("gagal", LoginSession.takeFailure(request).message());
        assertEquals(null, LoginSession.takeFailure(request));
        HttpSession session = request.getSession();
        assertEquals(null, session.getAttribute("coachbook.loginError"));
    }

    private void googleReturns(String email, boolean verified) {
        OidcIdToken token = new OidcIdToken(
                "token",
                Instant.now(),
                Instant.now().plusSeconds(60),
                Map.of("sub", "123", "email", email, "email_verified", verified, "name", "Raka P"));
        when(google.loadUser(any())).thenReturn(new DefaultOidcUser(java.util.List.of(), token));
    }
}
