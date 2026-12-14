package com.coachbook.backend.auth;

import java.nio.charset.StandardCharsets;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {

    static final int MIN_SECRET_BYTES = 32;

    // Who may call what. Rules are read top to bottom; the first match wins.
    @Bean
    public SecurityFilterChain api(HttpSecurity http, AuthErrorHandler errors) throws Exception {
        http.csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(rules -> rules.requestMatchers("/actuator/health/**")
                        .permitAll()
                        .requestMatchers(HttpMethod.POST, "/payment/webhook")
                        .permitAll()
                        .requestMatchers(HttpMethod.POST, "/auth/resolve")
                        .hasRole(Roles.SYSTEM)
                        .requestMatchers(HttpMethod.POST, "/payment/add", "/payment/checkStatus/**")
                        .hasAnyRole(Roles.CUSTOMER, Roles.ADMIN)
                        .requestMatchers(HttpMethod.GET, "/payment/getAll", "/payment/getById/**", "/payment/*/events")
                        .hasAnyRole(Roles.CUSTOMER, Roles.ADMIN)
                        .requestMatchers(HttpMethod.GET, "/sport/**", "/venue/**", "/coach/**", "/package/**")
                        .hasAnyRole(Roles.PUBLIC, Roles.CUSTOMER, Roles.COACH, Roles.ADMIN)
                        .requestMatchers(HttpMethod.GET, "/customer/getById/**")
                        .hasAnyRole(Roles.CUSTOMER, Roles.ADMIN)
                        .requestMatchers(HttpMethod.PUT, "/customer/update/**")
                        .hasAnyRole(Roles.CUSTOMER, Roles.ADMIN)
                        .requestMatchers(HttpMethod.GET, "/booking/slots")
                        .hasAnyRole(Roles.PUBLIC, Roles.CUSTOMER, Roles.COACH, Roles.ADMIN)
                        .requestMatchers(HttpMethod.POST, "/booking/add")
                        .hasAnyRole(Roles.CUSTOMER, Roles.ADMIN)
                        .requestMatchers(HttpMethod.GET, "/booking/getAll", "/booking/getById/**")
                        .hasAnyRole(Roles.CUSTOMER, Roles.COACH, Roles.ADMIN)
                        .requestMatchers(HttpMethod.PUT, "/booking/updateStatus/**")
                        .hasAnyRole(Roles.CUSTOMER, Roles.COACH, Roles.ADMIN)
                        .anyRequest()
                        .hasRole(Roles.ADMIN))
                .oauth2ResourceServer(server -> server.jwt(jwt -> jwt.jwtAuthenticationConverter(roleConverter()))
                        .authenticationEntryPoint(errors)
                        .accessDeniedHandler(errors))
                .exceptionHandling(
                        handling -> handling.authenticationEntryPoint(errors).accessDeniedHandler(errors));
        return http.build();
    }

    @Bean
    public JwtDecoder jwtDecoder(@Value("${coachbook.jwt.secret}") String secret) {
        byte[] key = secret == null ? new byte[0] : secret.getBytes(StandardCharsets.UTF_8);
        if (key.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("coachbook.jwt.secret (JWT_SECRET) must be at least 32 bytes");
        }
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(new SecretKeySpec(key, "HmacSHA256"))
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        decoder.setJwtValidator(TokenRules.validator());
        return decoder;
    }

    // "role": "ADMIN" in the token becomes the authority ROLE_ADMIN that hasRole("ADMIN") checks.
    private static JwtAuthenticationConverter roleConverter() {
        JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
        authorities.setAuthoritiesClaimName(TokenRules.ROLE_CLAIM);
        authorities.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authorities);
        return converter;
    }
}
