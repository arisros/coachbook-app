package com.coachbook.backend.transaction.payment;

import com.coachbook.backend.base.Status;
import java.util.List;

public class PaymentResponse {

    private Status status;
    private List<Payment> payment;

    public PaymentResponse() {}

    public PaymentResponse(List<Payment> payment) {
        this.status = Status.success();
        this.payment = payment;
    }

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
    }

    public List<Payment> getPayment() {
        return payment;
    }

    public void setPayment(List<Payment> payment) {
        this.payment = payment;
    }
}
