package com.coachbook.backend.master.customer;

import com.coachbook.backend.base.Status;
import java.util.List;

public class CustomerResponse {

    private Status status;
    private List<Customer> customer;

    public CustomerResponse() {}

    public CustomerResponse(List<Customer> customer) {
        this.status = Status.success();
        this.customer = customer;
    }

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
    }

    public List<Customer> getCustomer() {
        return customer;
    }

    public void setCustomer(List<Customer> customer) {
        this.customer = customer;
    }
}
