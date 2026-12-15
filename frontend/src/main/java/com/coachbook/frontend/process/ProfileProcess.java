package com.coachbook.frontend.process;

import com.coachbook.frontend.backend.BackendClient;
import com.coachbook.frontend.master.Customer;
import com.coachbook.frontend.master.Json;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import org.springframework.stereotype.Component;

// A customer reads and edits their own record; the email they log in with stays as it is.
@Component
public class ProfileProcess {

    private final BackendClient backend;
    private final ObjectMapper mapper;

    public ProfileProcess(BackendClient backend, ObjectMapper mapper) {
        this.backend = backend;
        this.mapper = mapper;
    }

    public Customer get(Long customerId) {
        return Json.first(mapper, backend.get("/customer/getById/" + customerId), "customer", Customer.class);
    }

    public void save(Long customerId, Customer form) {
        Map<String, Object> body = Json.body(mapper, form, "customerId");
        body.remove("customerNumber");
        body.put("email", get(customerId).email());
        backend.put("/customer/update/" + customerId, body);
    }

    public void savePhone(Long customerId, String phoneNumber) {
        Customer current = get(customerId);
        save(
                customerId,
                new Customer(
                        current.customerId(),
                        current.customerNumber(),
                        current.customerName(),
                        current.email(),
                        phoneNumber.trim(),
                        current.dateOfBirth(),
                        current.gender(),
                        current.address(),
                        current.photoUrl()));
    }
}
