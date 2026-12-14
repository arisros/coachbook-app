package com.coachbook.frontend.security;

import java.util.List;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.OidcUserInfo;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;

// The Google login result plus the CoachBook identity the backend resolved for it.
public class GoogleUser extends DefaultOidcUser implements CoachbookPrincipal {

    private final Identity identity;

    public GoogleUser(Identity identity, OidcIdToken idToken, OidcUserInfo userInfo) {
        super(List.of(new SimpleGrantedAuthority("ROLE_" + identity.role())), idToken, userInfo);
        this.identity = identity;
    }

    @Override
    public String role() {
        return identity.role();
    }

    @Override
    public String email() {
        return identity.email();
    }

    @Override
    public String displayName() {
        return identity.name();
    }

    @Override
    public Long customerId() {
        return identity.customerId();
    }

    @Override
    public Long coachId() {
        return identity.coachId();
    }
}
