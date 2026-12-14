package com.coachbook.frontend.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

@Component
public class LoginHandlers {

    // After login everybody lands on the home of their role, whatever page sent them to the login first.
    public AuthenticationSuccessHandler success() {
        return (HttpServletRequest request, HttpServletResponse response, Authentication authentication) ->
                response.sendRedirect(request.getContextPath()
                        + Roles.homeOf(((CoachbookPrincipal) authentication.getPrincipal()).role()));
    }

    public AuthenticationFailureHandler failure() {
        return (HttpServletRequest request, HttpServletResponse response, AuthenticationException exception) ->
                fail(request, response);
    }

    private static void fail(HttpServletRequest request, HttpServletResponse response) throws IOException {
        LoginSession.failIfNoReason(request, "Masuk gagal. Coba lagi.");
        response.sendRedirect(request.getContextPath() + "/login");
    }
}
