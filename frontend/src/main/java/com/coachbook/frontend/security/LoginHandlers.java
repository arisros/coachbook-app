package com.coachbook.frontend.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;
import org.springframework.security.web.savedrequest.RequestCache;
import org.springframework.security.web.savedrequest.SavedRequest;
import org.springframework.stereotype.Component;

@Component
public class LoginHandlers {

    private final RequestCache requestCache = new HttpSessionRequestCache();

    // Back to the page that asked for the login when this role may open it; otherwise the home of the role.
    public AuthenticationSuccessHandler success() {
        return (HttpServletRequest request, HttpServletResponse response, Authentication authentication) -> {
            String role = ((CoachbookPrincipal) authentication.getPrincipal()).role();
            SavedRequest saved = requestCache.getRequest(request, response);
            String target = Roles.homeOf(role);
            if (saved != null && "GET".equals(saved.getMethod())) {
                String path = URI.create(saved.getRedirectUrl()).getRawPath();
                String query =
                        withoutContinue(URI.create(saved.getRedirectUrl()).getRawQuery());
                if (path != null && Roles.mayOpen(role, path)) {
                    target = query.isEmpty() ? path : path + "?" + query;
                }
            }
            requestCache.removeRequest(request, response);
            response.sendRedirect(request.getContextPath() + target);
        };
    }

    // Spring Security adds a bare "continue" parameter to the saved URL; it is not part of the page asked for.
    static String withoutContinue(String query) {
        if (query == null) {
            return "";
        }
        return query.replaceAll("(^|&)continue(=[^&]*)?", "").replaceFirst("^&", "");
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
