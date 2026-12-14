package com.coachbook.frontend.process;

import com.coachbook.frontend.backend.BackendClient;
import com.coachbook.frontend.backend.BackendPath;
import com.coachbook.frontend.master.Json;
import com.coachbook.frontend.transaction.PaymentEventView;
import com.coachbook.frontend.transaction.PaymentView;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class PaymentProcess {

    private final BackendClient backend;
    private final ObjectMapper mapper;

    public PaymentProcess(BackendClient backend, ObjectMapper mapper) {
        this.backend = backend;
        this.mapper = mapper;
    }

    public List<PaymentView> getAll(String status, String q) {
        return Json.list(
                        mapper,
                        backend.get(BackendPath.of("/payment/getAll", "status", status)),
                        "payment",
                        PaymentView.class)
                .stream()
                .filter(p -> Json.matches(
                        q,
                        p.paymentNumber(),
                        p.booking().bookingNumber(),
                        p.booking().customer().customerName()))
                .toList();
    }

    public PaymentView getById(Long paymentId) {
        return Json.first(mapper, backend.get("/payment/getById/" + paymentId), "payment", PaymentView.class);
    }

    public List<PaymentView> forBooking(Long bookingId) {
        return Json.list(mapper, backend.get("/payment/getAll"), "payment", PaymentView.class).stream()
                .filter(p -> bookingId.equals(p.booking().bookingId()))
                .toList();
    }

    public List<PaymentEventView> events(Long paymentId) {
        return Json.list(
                mapper, backend.get("/payment/" + paymentId + "/events"), "paymentEvent", PaymentEventView.class);
    }

    // Asks mockpay directly, for a payment whose webhook never arrived.
    public PaymentView checkStatus(Long paymentId) {
        return Json.first(
                mapper, backend.post("/payment/checkStatus/" + paymentId, null), "payment", PaymentView.class);
    }
}
