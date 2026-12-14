package com.coachbook.frontend.security;

import java.util.List;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;

public class DemoUser extends User implements CoachbookPrincipal {

    private final Identity identity;

    public DemoUser(Identity identity, String password) {
        super(identity.email(), password, List.of(new SimpleGrantedAuthority("ROLE_" + identity.role())));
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
