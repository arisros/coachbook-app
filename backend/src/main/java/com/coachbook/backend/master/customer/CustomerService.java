package com.coachbook.backend.master.customer;

import com.coachbook.backend.base.Numbers;
import com.coachbook.backend.base.ServiceException;
import com.coachbook.backend.base.Validation;
import com.coachbook.backend.transaction.booking.BookingRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomerService {

    static final Set<String> GENDERS = Set.of("L", "P");

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private Clock clock;

    public List<Customer> getAllCustomer() {
        return customerRepository.findAll();
    }

    public Customer getCustomerById(Long customerId) throws ServiceException {
        return customerRepository.findById(customerId).orElseThrow(() -> notFound(customerId));
    }

    @Transactional
    public void saveCustomer(Customer customer) throws ServiceException {
        validate(customer, null);
        customer.setCustomerId(null);
        customer.setCustomerNumber(Numbers.placeholder());
        Customer saved = customerRepository.save(customer);
        saved.setCustomerNumber(Numbers.plain("CUS", saved.getCustomerId()));
    }

    // A customer editing their own profile keeps the email they log in with.
    public void updateCustomer(Long customerId, Customer customer, boolean keepEmail) throws ServiceException {
        Customer existing = getCustomerById(customerId);
        if (keepEmail) {
            customer.setEmail(existing.getEmail());
        }
        validate(customer, customerId);
        customer.setCustomerId(customerId);
        customer.setCustomerNumber(existing.getCustomerNumber());
        customerRepository.save(customer);
    }

    public void deleteCustomerById(Long customerId) throws ServiceException {
        Customer customer = getCustomerById(customerId);
        long bookings = bookingRepository.countByCustomerCustomerId(customerId);
        if (bookings > 0) {
            throw new ServiceException(
                    "Customer " + customer.getCustomerName() + " still has " + Validation.count(bookings, "booking"));
        }
        customerRepository.deleteById(customerId);
    }

    private void validate(Customer customer, Long customerId) {
        Validation.requireText(customer.getCustomerName(), "customerName");
        customer.setEmail(Validation.normalizeEmail(customer.getEmail()));
        Validation.requireEmail(customer.getEmail(), "email");
        Validation.optionalPhone(customer.getPhoneNumber(), "phoneNumber");
        if (customer.getGender() != null && !customer.getGender().isBlank()) {
            String gender = customer.getGender().trim().toUpperCase(Locale.ROOT);
            if (!GENDERS.contains(gender)) {
                throw new ServiceException("Field gender must be L or P");
            }
            customer.setGender(gender);
        } else {
            customer.setGender(null);
        }
        if (customer.getDateOfBirth() != null && customer.getDateOfBirth().isAfter(LocalDate.now(clock))) {
            throw new ServiceException("Field dateOfBirth must not be in the future");
        }
        customerRepository
                .findByEmailIgnoreCase(customer.getEmail())
                .filter(existing -> !existing.getCustomerId().equals(customerId))
                .ifPresent(existing -> {
                    throw new ServiceException("Customer with email " + customer.getEmail() + " already exists");
                });
    }

    private static ServiceException notFound(Long customerId) {
        return new ServiceException("Customer with id " + customerId + " not found");
    }
}
