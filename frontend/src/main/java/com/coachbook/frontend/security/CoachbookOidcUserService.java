package com.coachbook.frontend.security;

import com.coachbook.frontend.backend.BackendClient;
import com.coachbook.frontend.backend.BackendException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Component;

// Runs after Google has confirmed the person: asks the backend what that email is in CoachBook.
@Component
public class CoachbookOidcUserService implements OAuth2UserService<OidcUserRequest, OidcUser> {

    static final String ERROR_CODE = "coachbook_login";

    private final OAuth2UserService<OidcUserRequest, OidcUser> google;
    private final BackendClient backend;

    @Autowired
    public CoachbookOidcUserService(BackendClient backend) {
        this(backend, new OidcUserService());
    }

    CoachbookOidcUserService(BackendClient backend, OAuth2UserService<OidcUserRequest, OidcUser> google) {
        this.backend = backend;
        this.google = google;
    }

    @Override
    public OidcUser loadUser(OidcUserRequest request) throws OAuth2AuthenticationException {
        OidcUser user = google.loadUser(request);
        String mode = LoginSession.takeMode();
        if (!Boolean.TRUE.equals(user.getEmailVerified())) {
            throw refuse(mode, "Email Google ini belum terverifikasi, jadi belum bisa dipakai masuk.", null);
        }
        Identity identity;
        try {
            identity = backend.resolve(user.getEmail(), user.getFullName(), mode);
        } catch (BackendException e) {
            throw refuse(mode, loginMessage(user.getEmail(), mode, e), e);
        }
        return new GoogleUser(identity, user.getIdToken(), user.getUserInfo());
    }

    static String loginMessage(String email, String mode, BackendException e) {
        if (e.isUnreachable()) {
            return "CoachBook sedang tidak bisa dihubungi. Coba lagi sebentar lagi.";
        }
        if (LoginSession.MODE_COACH.equals(mode)) {
            return "Email " + email + " belum bisa masuk sebagai coach. " + e.getMessage();
        }
        return "Masuk gagal: " + e.getMessage();
    }

    private static OAuth2AuthenticationException refuse(String mode, String message, Throwable cause) {
        LoginSession.fail(message, mode);
        OAuth2Error error = new OAuth2Error(ERROR_CODE, message, null);
        return cause == null
                ? new OAuth2AuthenticationException(error, message)
                : new OAuth2AuthenticationException(error, cause);
    }
}
