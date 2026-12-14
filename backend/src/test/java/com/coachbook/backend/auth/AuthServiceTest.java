package com.coachbook.backend.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.coachbook.backend.base.ServiceException;
import com.coachbook.backend.master.coach.Coach;
import com.coachbook.backend.master.coach.CoachRepository;
import com.coachbook.backend.master.customer.Customer;
import com.coachbook.backend.master.customer.CustomerRepository;
import com.coachbook.backend.master.customer.CustomerService;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Spy
    private AuthProperties properties = new AuthProperties(List.of(" Admin@Example.com ", ""));

    @Mock
    private CoachRepository coachRepository;

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private CustomerService customerService;

    @InjectMocks
    private AuthService authService;

    @Test
    void testAdminEmailIsAdminInEveryMode() {
        Identity identity = authService.resolve(new ResolveRequest(" ADMIN@example.com", "Aris", "coach"));

        assertEquals(Roles.ADMIN, identity.role());
        assertEquals("admin@example.com", identity.email());
        assertNull(identity.customerId());
        verify(coachRepository, never()).findByEmailIgnoreCase(any());
    }

    @Test
    void testExistingCustomerKeepsTheirRecord() {
        Customer raka = customer(1L, "Raka Pratama");
        when(customerRepository.findByEmailIgnoreCase("raka@example.com")).thenReturn(Optional.of(raka));

        Identity identity = authService.resolve(new ResolveRequest("raka@example.com", "Raka G", "customer"));

        assertEquals(Roles.CUSTOMER, identity.role());
        assertEquals(1L, identity.customerId());
        assertEquals("Raka Pratama", identity.name());
        verify(customerService, never()).saveCustomer(any());
    }

    @Test
    void testFirstLoginCreatesTheCustomerFromGoogle() {
        when(customerRepository.findByEmailIgnoreCase("new@example.com")).thenReturn(Optional.empty());
        doAnswer(call -> {
                    call.<Customer>getArgument(0).setCustomerId(7L);
                    return null;
                })
                .when(customerService)
                .saveCustomer(any());

        Identity identity = authService.resolve(new ResolveRequest("new@example.com", " Nadia Putri ", null));

        assertEquals(Roles.CUSTOMER, identity.role());
        assertEquals(7L, identity.customerId());
        assertEquals("Nadia Putri", identity.name());
    }

    @Test
    void testNameFallsBackToTheEmailPrefix() {
        when(customerRepository.findByEmailIgnoreCase("budi.s@example.com")).thenReturn(Optional.empty());

        Identity identity = authService.resolve(new ResolveRequest("budi.s@example.com", " ", "customer"));

        assertEquals("budi.s", identity.name());
    }

    @Test
    void testRaceOnFirstLoginReadsTheWinnersRow() {
        when(customerRepository.findByEmailIgnoreCase("race@example.com"))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(customer(9L, "Race")));
        doThrow(new DataIntegrityViolationException("duplicate"))
                .when(customerService)
                .saveCustomer(any());

        assertEquals(
                9L,
                authService
                        .resolve(new ResolveRequest("race@example.com", "Race", "customer"))
                        .customerId());
    }

    @Test
    void testCoachModeNeedsACoachRecord() {
        when(coachRepository.findByEmailIgnoreCase("raka@example.com")).thenReturn(Optional.empty());

        ServiceException e = assertThrows(
                ServiceException.class,
                () -> authService.resolve(new ResolveRequest("raka@example.com", "Raka", "coach")));

        assertEquals(
                "Email raka@example.com is not registered as a coach; ask an admin to add it to the coach data",
                e.getMessage());
    }

    @Test
    void testCoachModeResolvesTheCoach() {
        Coach made = new Coach();
        made.setCoachId(1L);
        made.setCoachName("Coach Made");
        made.setActive(true);
        when(coachRepository.findByEmailIgnoreCase("made.surf@example.com")).thenReturn(Optional.of(made));

        Identity identity = authService.resolve(new ResolveRequest("made.surf@example.com", "Made", "COACH"));

        assertEquals(Roles.COACH, identity.role());
        assertEquals(1L, identity.coachId());
        assertEquals("Coach Made", identity.name());
    }

    @Test
    void testInactiveCoachIsTurnedAway() {
        Coach yoga = new Coach();
        yoga.setCoachName("Coach Yoga");
        yoga.setActive(false);
        when(coachRepository.findByEmailIgnoreCase("yoga@example.com")).thenReturn(Optional.of(yoga));

        ServiceException e = assertThrows(
                ServiceException.class,
                () -> authService.resolve(new ResolveRequest("yoga@example.com", "Yoga", "coach")));

        assertEquals("Coach Coach Yoga is not active; ask an admin", e.getMessage());
    }

    @Test
    void testBadModeAndBadEmail() {
        assertEquals(
                "Field mode must be customer or coach",
                assertThrows(
                                ServiceException.class,
                                () -> authService.resolve(new ResolveRequest("a@example.com", "A", "owner")))
                        .getMessage());
        assertThrows(ServiceException.class, () -> authService.resolve(new ResolveRequest("not-an-email", "A", null)));
    }

    private static Customer customer(Long id, String name) {
        Customer customer = new Customer();
        customer.setCustomerId(id);
        customer.setCustomerName(name);
        return customer;
    }
}
