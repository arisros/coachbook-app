package com.coachbook.backend.auth;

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

    // An admin may touch any customer; a customer only their own record.
    public void requireAdminOrCustomer(Long customerId) {
        if (isAdmin()) {
            return;
        }
        if (Roles.CUSTOMER.equals(role) && this.customerId != null && this.customerId.equals(customerId)) {
            return;
        }
        throw new AccessDeniedException("Not your data");
    }

    private static Long longClaim(Jwt jwt, String name) {
        Object value = jwt.getClaim(name);
        return value instanceof Number number ? number.longValue() : null;
    }
}
