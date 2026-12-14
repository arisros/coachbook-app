package com.coachbook.frontend.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.coachbook.frontend.backend.BackendClient;
import com.coachbook.frontend.backend.BackendException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("demo")
class AdminTransactionPagesTest {

    private static final String SURFING = "{\"packageId\":1,\"packageNumber\":\"PKT-20261201-0001\","
            + "\"coach\":{\"coachId\":1,\"coachName\":\"Coach Made\"},"
            + "\"sport\":{\"sportId\":1,\"sportName\":\"Surfing\",\"icon\":\"surf\"},"
            + "\"venue\":{\"venueId\":1,\"venueName\":\"Pantai Batu Bolong\"},"
            + "\"packageName\":\"Surfing pemula\",\"durationMinutes\":90,\"maxParticipants\":2,\"price\":350000,"
            + "\"active\":true}";
    private static final String SKATE = "{\"packageId\":4,\"packageNumber\":\"PKT-20261202-0004\","
            + "\"coach\":{\"coachId\":3,\"coachName\":\"Coach Dimas\"},"
            + "\"sport\":{\"sportId\":2,\"sportName\":\"Skateboard\",\"icon\":\"skate\"},"
            + "\"venue\":{\"venueId\":3,\"venueName\":\"Skatepark Kuningan\"},"
            + "\"packageName\":\"Skateboard dasar\",\"durationMinutes\":60,\"maxParticipants\":3,\"price\":150000,"
            + "\"active\":false}";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    @MockitoBean
    private BackendClient backend;

    private MockHttpSession admin;

    @BeforeEach
    void setUp() throws Exception {
        admin = login("admin");
        when(backend.get("/package/getAll")).thenReturn(read("{\"trainingPackage\":[" + SURFING + "," + SKATE + "]}"));
        when(backend.get("/package/getAll?activeOnly=true"))
                .thenReturn(read("{\"trainingPackage\":[" + SURFING + "]}"));
        when(backend.get("/package/getById/1")).thenReturn(read("{\"trainingPackage\":[" + SURFING + "]}"));
        when(backend.get("/coach/getAll"))
                .thenReturn(
                        read(
                                "{\"coach\":[{\"coachId\":1,\"coachName\":\"Coach Made\"},{\"coachId\":3,\"coachName\":\"Coach Dimas\"}]}"));
        when(backend.get("/sport/getAll"))
                .thenReturn(
                        read(
                                "{\"sport\":[{\"sportId\":1,\"sportName\":\"Surfing\"},{\"sportId\":2,\"sportName\":\"Skateboard\"}]}"));
        when(backend.get("/venue/getAll"))
                .thenReturn(read("{\"venue\":[{\"venueId\":1,\"venueName\":\"Pantai Batu Bolong\"}]}"));
        when(backend.get("/customer/getAll"))
                .thenReturn(
                        read(
                                "{\"customer\":[{\"customerId\":1,\"customerNumber\":\"CUS-0001\",\"customerName\":\"Raka Pratama\"}]}"));
    }

    private JsonNode read(String text) throws Exception {
        return json.readTree(text);
    }

    private MockHttpSession login(String account) throws Exception {
        return (MockHttpSession) mvc.perform(post("/login/demo")
                        .param("username", account)
                        .param("password", "demo")
                        .with(csrf()))
                .andReturn()
                .getRequest()
                .getSession();
    }

    private static String booking(long id, String status) {
        return "{\"bookingId\":" + id + ",\"bookingNumber\":\"BKG-20270109-000" + id + "\","
                + "\"customer\":{\"customerId\":1,\"customerNumber\":\"CUS-0001\",\"customerName\":\"Raka Pratama\"},"
                + "\"trainingPackage\":{\"packageId\":1,\"packageName\":\"Surfing pemula\"},"
                + "\"coach\":{\"coachId\":1,\"coachName\":\"Coach Made\"},\"venue\":{\"venueId\":1,\"venueName\":\"Pantai\"},"
                + "\"bookingDate\":\"2027-01-09\",\"startTime\":\"07:00\",\"endTime\":\"08:30\",\"durationMinutes\":90,"
                + "\"participants\":1,\"totalPrice\":350000,\"status\":\"" + status + "\"}";
    }

    private static String payment(long id, String status, long bookingId) {
        return "{\"paymentId\":" + id + ",\"paymentNumber\":\"PAY-20261215-000" + id + "\",\"booking\":"
                + booking(bookingId, "PENDING_PAYMENT") + ",\"amount\":350000,\"method\":\"QRIS\",\"status\":\""
                + status
                + "\",\"providerRef\":\"mp_abc\",\"checkoutUrl\":\"http://localhost:8095/checkout/mp_abc\","
                + "\"expiresAt\":\"2026-12-15T10:15:00\"}";
    }

    @Test
    void testOnlyAdminOpensTheTransactionPages() throws Exception {
        for (String url : new String[] {"/admin/paket", "/admin/booking", "/admin/booking/baru", "/admin/pembayaran"}) {
            mvc.perform(get(url).session(login("customer"))).andExpect(status().isForbidden());
            mvc.perform(get(url).session(login("coach"))).andExpect(status().isForbidden());
        }
        mvc.perform(post("/admin/booking/1/status")
                        .param("status", "CANCELLED")
                        .session(login("customer"))
                        .with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(post("/admin/pembayaran/1/cek").session(login("customer")).with(csrf()))
                .andExpect(status().isForbidden());
        verifyNoMoreInteractions(backend);
    }

    @Test
    void testPackageListFiltersBySport() throws Exception {
        mvc.perform(get("/admin/paket").session(admin))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Rp350.000")))
                .andExpect(content().string(containsString("Skateboard dasar")))
                .andExpect(content().string(containsString("Nonaktif")));
        mvc.perform(get("/admin/paket").param("sport", "surf").session(admin))
                .andExpect(content().string(containsString("Surfing pemula")))
                .andExpect(content().string(not(containsString("Skateboard dasar"))));
    }

    @Test
    void testPackageFormListsRelationsAndSendsIds() throws Exception {
        mvc.perform(get("/admin/paket/baru").session(admin))
                .andExpect(content().string(containsString("data-id=\"1\"")))
                .andExpect(content().string(containsString("value=\"Coach Dimas\"")))
                .andExpect(content().string(containsString("data-picker=\"coachId\"")));

        mvc.perform(post("/admin/paket/simpan")
                        .session(admin)
                        .with(csrf())
                        .param("coachId", "3")
                        .param("coachLabel", "Coach Dimas")
                        .param("sportId", "2")
                        .param("venueId", "1")
                        .param("packageName", "Skate anak")
                        .param("durationMinutes", "60")
                        .param("maxParticipants", "3")
                        .param("price", "175000"))
                .andExpect(redirectedUrl("/admin/paket"))
                .andExpect(flash().attribute("notice", "Paket Skate anak berhasil disimpan"));

        ArgumentCaptor<Map<String, Object>> body = ArgumentCaptor.captor();
        verify(backend).post(eq("/package/add"), body.capture());
        assertEquals(Map.of("coachId", 3L), body.getValue().get("coach"));
        assertEquals(Map.of("sportId", 2L), body.getValue().get("sport"));
        assertEquals(Map.of("venueId", 1L), body.getValue().get("venue"));
        assertEquals(false, body.getValue().get("active"));
    }

    @Test
    void testPackageWithoutAPickedCoachNeverReachesTheBackend() throws Exception {
        mvc.perform(post("/admin/paket/simpan")
                        .session(admin)
                        .with(csrf())
                        .param("coachLabel", "Coach Yang Tidak Ada")
                        .param("sportId", "2")
                        .param("venueId", "1")
                        .param("packageName", "X")
                        .param("durationMinutes", "60")
                        .param("maxParticipants", "3")
                        .param("price", "1000"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Pilih coach dari daftar")))
                .andExpect(content().string(containsString("value=\"Coach Yang Tidak Ada\"")));

        verify(backend, never()).post(eq("/package/add"), any());
    }

    @Test
    void testPackageEditOpensWithLabelsAndId() throws Exception {
        mvc.perform(get("/admin/paket/1/ubah").session(admin))
                .andExpect(content().string(containsString("value=\"Coach Made\"")))
                .andExpect(content().string(containsString("name=\"coachId\" value=\"1\"")))
                .andExpect(content().string(containsString("name=\"packageId\" value=\"1\"")));

        mvc.perform(post("/admin/paket/simpan")
                        .session(admin)
                        .with(csrf())
                        .param("packageId", "1")
                        .param("coachId", "1")
                        .param("sportId", "1")
                        .param("venueId", "1")
                        .param("packageName", "Surfing pemula")
                        .param("durationMinutes", "90")
                        .param("maxParticipants", "2")
                        .param("price", "350000")
                        .param("active", "true"))
                .andExpect(redirectedUrl("/admin/paket"));
        verify(backend).put(eq("/package/update/1"), any());
    }

    @Test
    void testPackageDeleteRefusalIsShown() throws Exception {
        when(backend.delete("/package/deleteById/1"))
                .thenThrow(new BackendException(400, "Package Surfing pemula is still used by 2 bookings"));

        mvc.perform(post("/admin/paket/1/hapus").session(admin).with(csrf()))
                .andExpect(flash().attribute("error", "Package Surfing pemula is still used by 2 bookings"));
    }

    @Test
    void testBookingListFiltersAndOffersOnlyWhatTheStatusAllows() throws Exception {
        when(backend.get("/booking/getAll"))
                .thenReturn(
                        read("{\"booking\":[" + booking(1, "CONFIRMED") + "," + booking(2, "PENDING_PAYMENT") + "]}"));

        mvc.perform(get("/admin/booking").session(admin))
                .andExpect(content().string(containsString("BKG-20270109-0001")))
                .andExpect(content().string(containsString("Tandai selesai")))
                .andExpect(content().string(containsString("data-delete-url=\"/admin/booking/2/hapus\"")))
                .andExpect(content().string(not(containsString("data-delete-url=\"/admin/booking/1/hapus\""))));
        mvc.perform(get("/admin/booking").param("status", "PENDING_PAYMENT").session(admin))
                .andExpect(content().string(containsString("BKG-20270109-0002")))
                .andExpect(content().string(not(containsString("BKG-20270109-0001"))));
    }

    @Test
    void testNewBookingStepOneThenTheFreeHours() throws Exception {
        mvc.perform(get("/admin/booking/baru").session(admin))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Lihat jam kosong")))
                .andExpect(content().string(not(containsString("2. Jam mulai"))));

        when(backend.get("/booking/slots?packageId=1&date=2027-01-14"))
                .thenReturn(read("{\"slot\":[{\"startTime\":\"06:00\",\"endTime\":\"07:30\",\"available\":true},"
                        + "{\"startTime\":\"06:30\",\"endTime\":\"08:00\",\"available\":false,"
                        + "\"reason\":\"Coach Made already has a booking\"}]}"));

        mvc.perform(get("/admin/booking/baru")
                        .param("customerId", "1")
                        .param("customerLabel", "Raka Pratama (CUS-0001)")
                        .param("packageId", "1")
                        .param("packageLabel", "Surfing pemula")
                        .param("date", "2027-01-14")
                        .session(admin))
                .andExpect(content().string(containsString("2. Jam mulai")))
                .andExpect(content().string(containsString("value=\"06:00\"")))
                .andExpect(content().string(containsString("value=\"06:30\" disabled=\"disabled\"")))
                .andExpect(content().string(containsString("Coach Made already has a booking")));
    }

    @Test
    void testBookingIsSavedForTheChosenCustomerAndOpensItsDetail() throws Exception {
        when(backend.post(eq("/booking/add"), any()))
                .thenReturn(read("{\"booking\":[" + booking(7, "PENDING_PAYMENT") + "]}"));

        mvc.perform(post("/admin/booking/simpan")
                        .session(admin)
                        .with(csrf())
                        .param("customerId", "1")
                        .param("packageId", "1")
                        .param("date", "2027-01-14")
                        .param("startTime", "06:00")
                        .param("participants", "2")
                        .param("notes", " bawa papan "))
                .andExpect(redirectedUrl("/admin/booking/7"))
                .andExpect(flash().attribute("notice", "Booking BKG-20270109-0007 dibuat, menunggu pembayaran"));

        ArgumentCaptor<Map<String, Object>> body = ArgumentCaptor.captor();
        verify(backend).post(eq("/booking/add"), body.capture());
        assertEquals(Map.of("customerId", 1L), body.getValue().get("customer"));
        assertEquals(Map.of("packageId", 1L), body.getValue().get("trainingPackage"));
        assertEquals("06:00", body.getValue().get("startTime"));
        assertEquals("bawa papan", body.getValue().get("notes"));
    }

    @Test
    void testRefusedBookingGoesBackToTheHoursWithTheReason() throws Exception {
        when(backend.post(eq("/booking/add"), any()))
                .thenThrow(new BackendException(400, "Coach Made already has a booking on 2027-01-14 06:00-07:30"));

        mvc.perform(post("/admin/booking/simpan")
                        .session(admin)
                        .with(csrf())
                        .param("customerId", "1")
                        .param("packageId", "1")
                        .param("date", "2027-01-14")
                        .param("startTime", "06:00")
                        .param("participants", "1"))
                .andExpect(redirectedUrl(
                        "/admin/booking/baru?customerId=1&packageId=1&date=2027-01-14&customerLabel=&packageLabel="))
                .andExpect(flash().attribute("error", "Coach Made already has a booking on 2027-01-14 06:00-07:30"));
    }

    @Test
    void testBookingWithoutAnHourIsRefusedBeforeTheBackend() throws Exception {
        mvc.perform(post("/admin/booking/simpan")
                        .session(admin)
                        .with(csrf())
                        .param("customerId", "1")
                        .param("packageId", "1")
                        .param("date", "2027-01-14")
                        .param("participants", "1"))
                .andExpect(flash().attribute("error", "Pilih jam mulai dari daftar jam kosong"));
        verify(backend, never()).post(eq("/booking/add"), any());
    }

    @Test
    void testDetailOfAPendingBookingShowsItsPaymentsAndActions() throws Exception {
        when(backend.get("/booking/getById/5"))
                .thenReturn(read("{\"booking\":[" + booking(5, "PENDING_PAYMENT") + "]}"));
        when(backend.get("/payment/getAll"))
                .thenReturn(read("{\"payment\":[" + payment(3, "PENDING", 5) + "," + payment(4, "PAID", 9) + "]}"));

        mvc.perform(get("/admin/booking/5").session(admin))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("PAY-20261215-0003")))
                .andExpect(content().string(not(containsString("PAY-20261215-0004"))))
                .andExpect(content().string(containsString("Halaman bayar")))
                .andExpect(content().string(containsString("Pindah jadwal")))
                .andExpect(content().string(containsString("Batalkan booking")))
                .andExpect(content().string(containsString("Hapus booking")))
                .andExpect(content().string(not(containsString("Tandai selesai"))));
    }

    @Test
    void testDetailOfAConfirmedBookingCannotBeDeleted() throws Exception {
        when(backend.get("/booking/getById/5")).thenReturn(read("{\"booking\":[" + booking(5, "CONFIRMED") + "]}"));
        when(backend.get("/payment/getAll")).thenReturn(read("{\"payment\":[]}"));

        mvc.perform(get("/admin/booking/5").session(admin))
                .andExpect(content().string(containsString("Tandai selesai")))
                .andExpect(content().string(not(containsString("Hapus booking"))))
                .andExpect(content().string(containsString("Belum ada pembayaran")));
    }

    @Test
    void testCancelSendsTheReasonEncodedInTheQuery() throws Exception {
        mvc.perform(post("/admin/booking/5/status")
                        .session(admin)
                        .with(csrf())
                        .param("status", "CANCELLED")
                        .param("reason", "ganti jadwal & libur"))
                .andExpect(redirectedUrl("/admin/booking/5"))
                .andExpect(flash().attribute("notice", "Booking dibatalkan"));

        verify(backend).put("/booking/updateStatus/5?status=CANCELLED&reason=ganti%20jadwal%20%26%20libur", null);
    }

    @Test
    void testCompleteFromTheListGoesBackToTheList() throws Exception {
        when(backend.put(eq("/booking/updateStatus/5?status=COMPLETED"), any()))
                .thenThrow(new BackendException(400, "A session can only be completed after it has started"));

        mvc.perform(post("/admin/booking/5/status")
                        .session(admin)
                        .with(csrf())
                        .param("status", "COMPLETED")
                        .param("back", "list"))
                .andExpect(redirectedUrl("/admin/booking"))
                .andExpect(flash().attribute("error", "A session can only be completed after it has started"));
    }

    @Test
    void testMoveAndDelete() throws Exception {
        mvc.perform(post("/admin/booking/5/pindah")
                        .session(admin)
                        .with(csrf())
                        .param("date", "2027-01-15")
                        .param("startTime", "09:00")
                        .param("participants", "2"))
                .andExpect(redirectedUrl("/admin/booking/5"));
        verify(backend).put(eq("/booking/update/5"), any());

        mvc.perform(post("/admin/booking/5/hapus").session(admin).with(csrf()))
                .andExpect(redirectedUrl("/admin/booking"))
                .andExpect(flash().attribute("notice", "Booking berhasil dihapus"));
        verify(backend).delete("/booking/deleteById/5");
    }

    @Test
    void testPaymentListFilterGoesToTheBackend() throws Exception {
        when(backend.get("/payment/getAll")).thenReturn(read("{\"payment\":[" + payment(3, "PENDING", 5) + "]}"));
        when(backend.get("/payment/getAll?status=REFUND_DUE"))
                .thenReturn(read("{\"payment\":[" + payment(6, "REFUND_DUE", 8) + "]}"));

        mvc.perform(get("/admin/pembayaran").session(admin))
                .andExpect(content().string(containsString("PAY-20261215-0003")))
                .andExpect(content().string(containsString("Menunggu")));
        mvc.perform(get("/admin/pembayaran").param("status", "REFUND_DUE").session(admin))
                .andExpect(content().string(containsString("PAY-20261215-0006")))
                .andExpect(content().string(containsString("Perlu refund")))
                .andExpect(content().string(not(containsString("PAY-20261215-0003"))));
    }

    @Test
    void testPaymentDetailShowsTheEventsAndChecksStatus() throws Exception {
        when(backend.get("/payment/getById/3")).thenReturn(read("{\"payment\":[" + payment(3, "PENDING", 5) + "]}"));
        when(backend.get("/payment/3/events"))
                .thenReturn(read("{\"paymentEvent\":[{\"id\":1,\"eventId\":\"evt_1\",\"type\":\"payment.paid\","
                        + "\"source\":\"WEBHOOK\",\"outcome\":\"REJECTED\",\"rawPayload\":\"{\\\"amount\\\": 1}\","
                        + "\"receivedAt\":\"2026-12-15T10:05:00\"}]}"));

        mvc.perform(get("/admin/pembayaran/3").session(admin))
                .andExpect(content().string(containsString("evt_1")))
                .andExpect(content().string(containsString("REJECTED")))
                .andExpect(content().string(containsString("Buka halaman bayar mockpay")));

        when(backend.post("/payment/checkStatus/3", null))
                .thenReturn(read("{\"payment\":[" + payment(3, "PAID", 5) + "]}"));
        mvc.perform(post("/admin/pembayaran/3/cek").session(admin).with(csrf()))
                .andExpect(redirectedUrl("/admin/pembayaran/3"))
                .andExpect(flash().attribute("notice", "Status dari mockpay: Dibayar"));
    }

    @Test
    void testStatusCheckRefusalIsShown() throws Exception {
        when(backend.post("/payment/checkStatus/3", null))
                .thenThrow(
                        new BackendException(400, "Cannot check payment PAY-20261215-0003: mockpay cannot be reached"));

        mvc.perform(post("/admin/pembayaran/3/cek").session(admin).with(csrf()))
                .andExpect(flash().attribute(
                                "error", "Cannot check payment PAY-20261215-0003: mockpay cannot be reached"));
    }
}
