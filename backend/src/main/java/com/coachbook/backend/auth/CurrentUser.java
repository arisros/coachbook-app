package com.coachbook.backend.auth;

import com.coachbook.backend.base.GlobalExceptionHandler;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.Jwt;

public record CurrentUser(String subject, String role, Long customerId, Long coachId) {

    public static CurrentUser from(Jwt jwt) {
        return new CurrentUser(
                jwt.getSubject(),
                jwt.getClaimAsString(TokenRules.ROLE_CLAIM),
                longClaim(jwt, "customerId"),
                longClaim(jwt, "coachId"));
    }

    public boolean isAdmin() {
        return Roles.ADMIN.equals(role);
    }

    public boolean isCustomer(Long id) {
        return Roles.CUSTOMER.equals(role) && customerId != null && customerId.equals(id);
    }

    public boolean isCoach(Long id) {
        return Roles.COACH.equals(role) && coachId != null && coachId.equals(id);
    }

    // An admin may touch any customer; a customer only their own record.
    public void requireAdminOrCustomer(Long customerId) {
        if (!isAdmin() && !isCustomer(customerId)) {
            throw new AccessDeniedException(GlobalExceptionHandler.ACCESS_DENIED);
        }
    }

    private static Long longClaim(Jwt jwt, String name) {
        Object value = jwt.getClaim(name);
        return value instanceof Number number ? number.longValue() : null;
    }
}
