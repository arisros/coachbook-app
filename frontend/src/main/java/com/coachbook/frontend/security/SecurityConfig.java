package com.coachbook.frontend.security;

import com.coachbook.frontend.FrontendProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {

    // Who may open what. Pages for visitors stay open; each area needs its role.
    @Bean
    public SecurityFilterChain web(
            HttpSecurity http,
            FrontendProperties properties,
            CoachbookOidcUserService oidcUsers,
            LoginHandlers handlers)
            throws Exception {
        http.authorizeHttpRequests(rules -> rules.requestMatchers("/admin/**")
                        .hasRole(Roles.ADMIN)
                        .requestMatchers("/coach/**")
                        .hasRole(Roles.COACH)
                        .requestMatchers("/me/**")
                        .hasRole(Roles.CUSTOMER)
                        .anyRequest()
                        .permitAll())
                .oauth2Login(login -> login.loginPage("/login")
                        .userInfoEndpoint(info -> info.oidcUserService(oidcUsers))
                        .successHandler(handlers.success())
                        .failureHandler(handlers.failure()))
                .logout(logout -> logout.logoutSuccessUrl("/"));
        if (properties.demo().enabled()) {
            http.formLogin(form -> form.loginPage("/login")
                    .loginProcessingUrl("/login/demo")
                    .successHandler(handlers.success())
                    .failureHandler(handlers.failure()));
        }
        return http.build();
    }
}
