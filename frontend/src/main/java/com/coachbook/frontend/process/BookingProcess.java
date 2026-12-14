package com.coachbook.frontend.process;

import com.coachbook.frontend.backend.BackendClient;
import com.coachbook.frontend.backend.BackendPath;
import com.coachbook.frontend.master.Customer;
import com.coachbook.frontend.master.Json;
import com.coachbook.frontend.transaction.BookingView;
import com.coachbook.frontend.transaction.SlotView;
import com.coachbook.frontend.transaction.TrainingPackage;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class BookingProcess {

    private final BackendClient backend;
    private final ObjectMapper mapper;

    public BookingProcess(BackendClient backend, ObjectMapper mapper) {
        this.backend = backend;
        this.mapper = mapper;
    }

    public List<BookingView> getAll(String date, String status, String q) {
        return Json.list(
                        mapper,
                        backend.get(BackendPath.of("/booking/getAll", "date", date)),
                        "booking",
                        BookingView.class)
                .stream()
                .filter(b -> status == null || status.isBlank() || status.equals(b.status()))
                .filter(b -> Json.matches(q, b.bookingNumber(), b.customer().customerName()))
                .toList();
    }

    public BookingView getById(Long bookingId) {
        return Json.first(mapper, backend.get("/booking/getById/" + bookingId), "booking", BookingView.class);
    }

    public List<Customer> customers() {
        return Json.list(mapper, backend.get("/customer/getAll"), "customer", Customer.class);
    }

    public List<TrainingPackage> activePackages() {
        return Json.list(
                mapper, backend.get("/package/getAll?activeOnly=true"), "trainingPackage", TrainingPackage.class);
    }

    public List<SlotView> slots(Long packageId, String date) {
        return Json.list(
                mapper,
                backend.get(BackendPath.of("/booking/slots", "packageId", packageId, "date", date)),
                "slot",
                SlotView.class);
    }

    // An admin books for a customer, so the customer id goes in the body; the backend checks everything else.
    public BookingView add(
            Long customerId, Long packageId, String date, String startTime, Integer participants, String notes) {
        if (customerId == null) {
            throw new IllegalArgumentException("Pilih pelanggan dari daftar yang muncul saat mengetik");
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("customer", Map.of("customerId", customerId));
        body.put("trainingPackage", Map.of("packageId", packageId));
        body.put("bookingDate", date);
        body.put("startTime", startTime);
        body.put("participants", participants);
        body.put("notes", blankToNull(notes));
        return Json.first(mapper, backend.post("/booking/add", body), "booking", BookingView.class);
    }

    public void move(Long bookingId, String date, String startTime, Integer participants, String notes) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("bookingDate", date);
        body.put("startTime", startTime);
        body.put("participants", participants);
        body.put("notes", blankToNull(notes));
        backend.put("/booking/update/" + bookingId, body);
    }

    public void setStatus(Long bookingId, String status, String reason) {
        backend.put(BackendPath.of("/booking/updateStatus/" + bookingId, "status", status, "reason", reason), null);
    }

    public void delete(Long bookingId) {
        backend.delete("/booking/deleteById/" + bookingId);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
