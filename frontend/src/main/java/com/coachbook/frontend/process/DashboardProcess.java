package com.coachbook.frontend.process;

import com.coachbook.frontend.backend.BackendClient;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class DashboardProcess {

    public record Counter(String label, int value, String hint) {}

    private final BackendClient backend;

    public DashboardProcess(BackendClient backend) {
        this.backend = backend;
    }

    public List<Counter> adminCounters() {
        JsonNode bookings = backend.get("/booking/getAll").path("booking");
        int waiting = 0;
        for (JsonNode booking : bookings) {
            if ("PENDING_PAYMENT".equals(booking.path("status").asText())) {
                waiting++;
            }
        }
        int refunds =
                backend.get("/payment/getAll?status=REFUND_DUE").path("payment").size();
        return List.of(
                new Counter("Olahraga", size("/sport/getAll", "sport"), "master"),
                new Counter("Lapangan", size("/venue/getAll", "venue"), "master"),
                new Counter("Coach", size("/coach/getAll", "coach"), "master"),
                new Counter("Pelanggan", size("/customer/getAll", "customer"), "master"),
                new Counter("Paket latihan", size("/package/getAll", "trainingPackage"), "transaksi"),
                new Counter("Booking", bookings.size(), "transaksi"),
                new Counter("Menunggu bayar", waiting, "booking yang belum dibayar"),
                new Counter("Perlu refund", refunds, "uang masuk setelah booking batal"));
    }

    // Bookings the logged-in customer or coach may see; the backend filters by the token.
    public int ownBookings() {
        return size("/booking/getAll", "booking");
    }

    private int size(String path, String key) {
        return backend.get(path).path(key).size();
    }
}
