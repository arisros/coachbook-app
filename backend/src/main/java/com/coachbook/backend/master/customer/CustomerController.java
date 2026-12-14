package com.coachbook.backend.master.customer;

import com.coachbook.backend.base.Status;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/customer")
public class CustomerController {

    @Autowired
    private CustomerService customerService;

    @PostMapping("/add")
    public ResponseEntity<Status> addCustomer(@RequestBody Customer customer) {
        customerService.saveCustomer(customer);
        return ResponseEntity.ok(Status.success());
    }

    @GetMapping("/getAll")
    public ResponseEntity<CustomerResponse> getAllCustomer() {
        return ResponseEntity.ok(new CustomerResponse(customerService.getAllCustomer()));
    }

    @GetMapping("/getById/{customerId}")
    public ResponseEntity<CustomerResponse> getCustomerById(@PathVariable Long customerId) {
        return ResponseEntity.ok(new CustomerResponse(List.of(customerService.getCustomerById(customerId))));
    }

    @PutMapping("/update/{customerId}")
    public ResponseEntity<Status> updateCustomer(@PathVariable Long customerId, @RequestBody Customer customer) {
        customerService.updateCustomer(customerId, customer);
        return ResponseEntity.ok(Status.success());
    }

    @DeleteMapping("/deleteById/{customerId}")
    public ResponseEntity<Status> deleteCustomerById(@PathVariable Long customerId) {
        customerService.deleteCustomerById(customerId);
        return ResponseEntity.ok(Status.success());
    }
}
