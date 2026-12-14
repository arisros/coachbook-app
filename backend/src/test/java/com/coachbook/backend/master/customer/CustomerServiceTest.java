package com.coachbook.backend.master.customer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.coachbook.backend.base.ServiceException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CustomerServiceTest {

    @Mock
    private CustomerRepository customerRepository;

    @Spy
    private Clock clock = Clock.fixed(Instant.parse("2026-12-14T03:00:00Z"), ZoneId.of("Asia/Jakarta"));

    @InjectMocks
    private CustomerService customerService;

    private Customer customer;

    @BeforeEach
    void setUp() {
        customer = new Customer();
        customer.setCustomerName("Raka Pratama");
        customer.setEmail(" Raka.Pratama@Example.com ");
        customer.setPhoneNumber("081300000001");
        customer.setGender("l");
    }

    @Test
    void testSaveCustomerGetsNextNumber() {
        Customer last = new Customer();
        last.setCustomerNumber("CUS-0041");
        when(customerRepository.findTopByOrderByCustomerNumberDesc()).thenReturn(Optional.of(last));

        customerService.saveCustomer(customer);

        assertEquals("CUS-0042", customer.getCustomerNumber());
        assertEquals("raka.pratama@example.com", customer.getEmail());
        assertEquals("L", customer.getGender());
        verify(customerRepository).save(customer);
    }

    @Test
    void testFirstCustomerNumber() {
        when(customerRepository.findTopByOrderByCustomerNumberDesc()).thenReturn(Optional.empty());

        assertEquals("CUS-0001", customerService.nextNumber());
    }

    @Test
    void testPhoneIsOptional() {
        customer.setPhoneNumber(null);
        customer.setGender(" ");

        customerService.saveCustomer(customer);

        assertNull(customer.getGender());
        verify(customerRepository).save(customer);
    }

    @Test
    void testDuplicateEmail() {
        Customer existing = new Customer();
        existing.setCustomerId(3L);
        when(customerRepository.findByEmailIgnoreCase("raka.pratama@example.com"))
                .thenReturn(Optional.of(existing));

        ServiceException e = assertThrows(ServiceException.class, () -> customerService.saveCustomer(customer));

        assertEquals("Customer with email raka.pratama@example.com already exists", e.getMessage());
        verify(customerRepository, never()).save(any());
    }

    @Test
    void testBirthDateInTheFuture() {
        customer.setDateOfBirth(LocalDate.of(2027, 1, 1));

        ServiceException e = assertThrows(ServiceException.class, () -> customerService.saveCustomer(customer));

        assertEquals("Field dateOfBirth must not be in the future", e.getMessage());
    }

    @Test
    void testInvalidGender() {
        customer.setGender("X");

        ServiceException e = assertThrows(ServiceException.class, () -> customerService.saveCustomer(customer));

        assertEquals("Field gender must be L or P", e.getMessage());
    }

    @Test
    void testUpdateKeepsCustomerNumber() {
        Customer existing = new Customer();
        existing.setCustomerId(1L);
        existing.setCustomerNumber("CUS-0001");
        when(customerRepository.findById(1L)).thenReturn(Optional.of(existing));
        customer.setCustomerNumber("CUS-9999");

        customerService.updateCustomer(1L, customer, false);

        assertEquals("CUS-0001", customer.getCustomerNumber());
        assertEquals(1L, customer.getCustomerId());
        assertEquals("raka.pratama@example.com", customer.getEmail());
    }

    @Test
    void testSelfUpdateKeepsLoginEmail() {
        Customer existing = new Customer();
        existing.setCustomerId(1L);
        existing.setCustomerNumber("CUS-0001");
        existing.setEmail("raka@gmail.com");
        when(customerRepository.findById(1L)).thenReturn(Optional.of(existing));

        customerService.updateCustomer(1L, customer, true);

        assertEquals("raka@gmail.com", customer.getEmail());
    }
}
