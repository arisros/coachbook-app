package com.coachbook.backend.auth;

import com.coachbook.backend.base.ServiceException;
import com.coachbook.backend.base.Validation;
import com.coachbook.backend.master.coach.Coach;
import com.coachbook.backend.master.coach.CoachRepository;
import com.coachbook.backend.master.customer.Customer;
import com.coachbook.backend.master.customer.CustomerRepository;
import com.coachbook.backend.master.customer.CustomerService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    @Autowired
    private AuthProperties properties;

    @Autowired
    private CoachRepository coachRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private CustomerService customerService;

    // An admin email is always ADMIN. Otherwise the mode picked before Google decides: coach needs a matching
    // active coach record, customer is created on the first login.
    public Identity resolve(ResolveRequest request) throws ServiceException {
        String email = Validation.normalizeEmail(request.email());
        Validation.requireEmail(email, "email");
        String name = request.name() == null || request.name().isBlank()
                ? email.substring(0, email.indexOf('@'))
                : request.name().trim();
        if (properties.isAdmin(email)) {
            return new Identity(Roles.ADMIN, email, name, null, null);
        }
        String mode = request.mode() == null
                ? ResolveRequest.MODE_CUSTOMER
                : request.mode().trim().toLowerCase();
        return switch (mode) {
            case ResolveRequest.MODE_COACH -> coach(email);
            case ResolveRequest.MODE_CUSTOMER -> customer(email, name);
            default -> throw new ServiceException("Field mode must be customer or coach");
        };
    }

    private Identity coach(String email) {
        Coach coach = coachRepository
                .findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ServiceException(
                        "Email " + email + " is not registered as a coach; ask an admin to add it to the coach data"));
        if (!coach.getActive()) {
            throw new ServiceException("Coach " + coach.getCoachName() + " is not active; ask an admin");
        }
        return new Identity(Roles.COACH, email, coach.getCoachName(), null, coach.getCoachId());
    }

    private Identity customer(String email, String name) {
        Customer customer = customerRepository.findByEmailIgnoreCase(email).orElseGet(() -> create(email, name));
        return new Identity(Roles.CUSTOMER, email, customer.getCustomerName(), customer.getCustomerId(), null);
    }

    // Two first logins at the same moment: the loser hits the unique email and reads the winner's row instead.
    private Customer create(String email, String name) {
        Customer customer = new Customer();
        customer.setCustomerName(name);
        customer.setEmail(email);
        try {
            customerService.saveCustomer(customer);
            return customer;
        } catch (DataIntegrityViolationException e) {
            return customerRepository.findByEmailIgnoreCase(email).orElseThrow(() -> e);
        }
    }
}
