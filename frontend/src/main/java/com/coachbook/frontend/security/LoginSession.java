package com.coachbook.frontend.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

// What the login page and the Google round trip hand to each other through the session.
public final class LoginSession {

    public static final String MODE_CUSTOMER = "customer";
    public static final String MODE_COACH = "coach";

    private static final String MODE = "coachbook.loginMode";
    private static final String ERROR = "coachbook.loginError";
    private static final String ERROR_MODE = "coachbook.loginErrorMode";

    public record Failure(String message, String mode) {}

    private LoginSession() {}

    public static String normalizeMode(String mode) {
        return MODE_COACH.equalsIgnoreCase(mode) ? MODE_COACH : MODE_CUSTOMER;
    }

    public static void chooseMode(HttpServletRequest request, String mode) {
        request.getSession().setAttribute(MODE, normalizeMode(mode));
    }

    // Read once when Google sends the person back; a login without a chosen mode is a customer login.
    public static String takeMode() {
        HttpSession session = session();
        if (session == null) {
            return MODE_CUSTOMER;
        }
        Object mode = session.getAttribute(MODE);
        session.removeAttribute(MODE);
        return mode == null ? MODE_CUSTOMER : mode.toString();
    }

    public static void fail(String message, String mode) {
        HttpSession session = session();
        if (session != null) {
            session.setAttribute(ERROR, message);
            session.setAttribute(ERROR_MODE, mode);
        }
    }

    public static void fail(HttpServletRequest request, String message, String mode) {
        request.getSession().setAttribute(ERROR, message);
        request.getSession().setAttribute(ERROR_MODE, mode);
    }

    public static void failIfNoReason(HttpServletRequest request, String message) {
        if (request.getSession().getAttribute(ERROR) == null) {
            request.getSession().setAttribute(ERROR, message);
        }
    }

    public static Failure takeFailure(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null || session.getAttribute(ERROR) == null) {
            return null;
        }
        Failure failure = new Failure(
                session.getAttribute(ERROR).toString(),
                session.getAttribute(ERROR_MODE) == null
                        ? null
                        : session.getAttribute(ERROR_MODE).toString());
        session.removeAttribute(ERROR);
        session.removeAttribute(ERROR_MODE);
        return failure;
    }

    private static HttpSession session() {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes
                ? attributes.getRequest().getSession(false)
                : null;
    }
}
