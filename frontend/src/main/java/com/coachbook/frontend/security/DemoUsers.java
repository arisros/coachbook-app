package com.coachbook.frontend.security;

import com.coachbook.frontend.FrontendProperties;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Component;

// Profile "demo": three fixed accounts so the app and the E2E tests work without a Google client.
@Component
@ConditionalOnProperty(name = "coachbook.demo.enabled", havingValue = "true")
public class DemoUsers implements UserDetailsService {

    private final Map<String, Identity> accounts;
    private final String password;

    public DemoUsers(FrontendProperties properties) {
        FrontendProperties.Demo demo = properties.demo();
        this.password = "{noop}" + demo.password();
        this.accounts = Map.of(
                "admin", new Identity(Roles.ADMIN, "admin@coachbook.test", "Admin CoachBook", null, null),
                "coach", new Identity(Roles.COACH, "made.surf@example.com", "Coach Made", null, demo.coachId()),
                "customer",
                        new Identity(
                                Roles.CUSTOMER, "raka.pratama@example.com", "Raka Pratama", demo.customerId(), null));
    }

    @Override
    public UserDetails loadUserByUsername(String username) {
        Identity identity = accounts.get(username);
        if (identity == null) {
            throw new UsernameNotFoundException("No demo account " + username);
        }
        return new DemoUser(identity, password);
    }
}
