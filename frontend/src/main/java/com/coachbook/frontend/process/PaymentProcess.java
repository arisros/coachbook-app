package com.coachbook.frontend.process;

import com.coachbook.frontend.backend.BackendClient;
import com.coachbook.frontend.backend.BackendPath;
import com.coachbook.frontend.master.Json;
import com.coachbook.frontend.transaction.PaymentEventView;
import com.coachbook.frontend.transaction.PaymentView;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
                        p.booking().customerName()))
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

    // Pay a booking: the backend returns the payment that is still open, or starts a new attempt after a failed one.
    public PaymentView pay(Long bookingId, String method) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("booking", Map.of("bookingId", bookingId));
        if (method != null && !method.isBlank()) {
            body.put("method", method);
        }
        return Json.first(mapper, backend.post("/payment/add", body), "payment", PaymentView.class);
    }

    // Asks mockpay directly, for a payment whose webhook never arrived.
    public PaymentView checkStatus(Long paymentId) {
        return Json.first(
                mapper, backend.post("/payment/checkStatus/" + paymentId, null), "payment", PaymentView.class);
    }
}
