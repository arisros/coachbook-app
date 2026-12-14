package com.coachbook.frontend.process;

import com.coachbook.frontend.backend.BackendClient;
import com.coachbook.frontend.master.Customer;
import com.coachbook.frontend.master.Json;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class CustomerProcess {

    public record Row(Customer customer, int bookings) {}

    private final BackendClient backend;
    private final ObjectMapper mapper;

    public CustomerProcess(BackendClient backend, ObjectMapper mapper) {
        this.backend = backend;
        this.mapper = mapper;
    }

    public List<Row> getAll(String q) {
        Map<Long, Integer> bookings = new HashMap<>();
        for (JsonNode booking : backend.get("/booking/getAll").path("booking")) {
            bookings.merge(booking.path("customer").path("customerId").asLong(), 1, Integer::sum);
        }
        return Json.list(mapper, backend.get("/customer/getAll"), "customer", Customer.class).stream()
                .filter(customer -> Json.matches(
                        q,
                        customer.customerName(),
                        customer.email(),
                        customer.customerNumber(),
                        customer.phoneNumber()))
                .map(customer -> new Row(customer, bookings.getOrDefault(customer.customerId(), 0)))
                .toList();
    }

    public Customer getById(Long customerId) {
        return Json.first(mapper, backend.get("/customer/getById/" + customerId), "customer", Customer.class);
    }

    public void save(Customer form) {
        Map<String, Object> body = Json.body(mapper, form, "customerId");
        body.remove("customerNumber");
        if (form.customerId() == null) {
            backend.post("/customer/add", body);
        } else {
            backend.put("/customer/update/" + form.customerId(), body);
        }
    }

    public void delete(Long customerId) {
        backend.delete("/customer/deleteById/" + customerId);
    }
}
