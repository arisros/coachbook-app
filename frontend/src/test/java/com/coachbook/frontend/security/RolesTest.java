package com.coachbook.frontend.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RolesTest {

    @Test
    void testEachAreaBelongsToOneRole() {
        assertTrue(Roles.mayOpen(Roles.ADMIN, "/admin/booking"));
        assertFalse(Roles.mayOpen(Roles.CUSTOMER, "/admin"));
        assertTrue(Roles.mayOpen(Roles.CUSTOMER, "/me/booking/5"));
        assertFalse(Roles.mayOpen(Roles.ADMIN, "/me/booking"));
        assertTrue(Roles.mayOpen(Roles.COACH, "/coach/jadwal"));
        assertFalse(Roles.mayOpen(Roles.CUSTOMER, "/coach/jadwal"));
    }

    @Test
    void testSpringsContinueMarkerIsDroppedFromTheSavedQuery() {
        assertEquals("packageId=1", LoginHandlers.withoutContinue("packageId=1&continue"));
        assertEquals("", LoginHandlers.withoutContinue("continue"));
        assertEquals("a=1&b=2", LoginHandlers.withoutContinue("continue&a=1&b=2"));
        assertEquals("", LoginHandlers.withoutContinue(null));
    }

    @Test
    void testPublicPagesAreOpenToEveryone() {
        for (String role : new String[] {Roles.ADMIN, Roles.COACH, Roles.CUSTOMER}) {
            assertTrue(Roles.mayOpen(role, "/paket"));
            assertTrue(Roles.mayOpen(role, "/"));
        }
    }
}
