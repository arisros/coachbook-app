package com.coachbook.frontend.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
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
class CustomerAreaTest {

    private static final String SURFING = "{\"packageId\":1,\"packageNumber\":\"PKT-1\","
            + "\"coach\":{\"coachId\":1,\"coachName\":\"Coach Made\",\"rating\":4.9},"
            + "\"sport\":{\"sportId\":1,\"sportName\":\"Surfing\",\"icon\":\"surf\"},"
            + "\"venue\":{\"venueId\":1,\"venueName\":\"Pantai Batu Bolong\",\"city\":\"Badung\"},"
            + "\"packageName\":\"Surfing pemula\",\"durationMinutes\":90,\"maxParticipants\":2,\"price\":350000,"
            + "\"active\":true}";
    private static final String SKATE = "{\"packageId\":4,\"packageNumber\":\"PKT-4\","
            + "\"coach\":{\"coachId\":3,\"coachName\":\"Coach Dimas\",\"rating\":4.7},"
            + "\"sport\":{\"sportId\":2,\"sportName\":\"Skateboard\",\"icon\":\"skate\"},"
            + "\"venue\":{\"venueId\":3,\"venueName\":\"Skatepark Kuningan\",\"city\":\"Jakarta Selatan\"},"
            + "\"packageName\":\"Skateboard dasar\",\"durationMinutes\":60,\"maxParticipants\":3,\"price\":150000,"
            + "\"active\":true}";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    @MockitoBean
    private BackendClient backend;

    private MockHttpSession raka;

    @BeforeEach
    void setUp() throws Exception {
        raka = login("customer");
        when(backend.get("/package/getAll?activeOnly=true"))
                .thenReturn(read("{\"trainingPackage\":[" + SURFING + "," + SKATE + "]}"));
        when(backend.get("/package/getById/1")).thenReturn(read("{\"trainingPackage\":[" + SURFING + "]}"));
        when(backend.get("/customer/getById/1"))
                .thenReturn(read(
                        "{\"customer\":[{\"customerId\":1,\"customerNumber\":\"CUS-0001\",\"customerName\":\"Raka Pratama\","
                                + "\"email\":\"raka.pratama@example.com\",\"phoneNumber\":\"081300000001\"}]}"));
        when(backend.get("/coach/getById/1"))
                .thenReturn(read("{\"coach\":[{\"coachId\":1,\"coachName\":\"Coach Made\",\"experienceYears\":8,"
                        + "\"rating\":4.9,\"bio\":\"Surfer lokal Canggu\",\"active\":true}]}"));
        when(backend.get("/venue/getById/1"))
                .thenReturn(
                        read("{\"venue\":[{\"venueId\":1,\"venueName\":\"Pantai Batu Bolong\",\"address\":\"Jl. Pantai"
                                + " Batu Bolong\",\"city\":\"Badung\",\"latitude\":-8.659,\"longitude\":115.13,"
                                + "\"courtCount\":1,\"openTime\":\"05:30\",\"closeTime\":\"18:00\"}]}"));
        when(backend.get("/coach/1/availability"))
                .thenReturn(
                        read("{\"availability\":[{\"dayOfWeek\":1,\"startTime\":\"06:00\",\"endTime\":\"11:00\"}]}"));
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

    private static String booking(long id, String status, String date) {
        return "{\"bookingId\":" + id + ",\"bookingNumber\":\"BKG-20270109-000" + id + "\","
                + "\"customer\":{\"customerId\":1,\"customerNumber\":\"CUS-0001\",\"customerName\":\"Raka Pratama\"},"
                + "\"trainingPackage\":{\"packageId\":1,\"packageName\":\"Surfing pemula\","
                + "\"sport\":{\"sportId\":1,\"sportName\":\"Surfing\",\"icon\":\"surf\"}},"
                + "\"coach\":{\"coachId\":1,\"coachName\":\"Coach Made\"},"
                + "\"venue\":{\"venueId\":1,\"venueName\":\"Pantai Batu Bolong\",\"city\":\"Badung\"},"
                + "\"bookingDate\":\"" + date
                + "\",\"startTime\":\"07:00\",\"endTime\":\"08:30\",\"durationMinutes\":90,"
                + "\"participants\":1,\"totalPrice\":350000,\"status\":\"" + status + "\"}";
    }

    private static String payment(long id, String status, boolean withCheckout) {
        return "{\"paymentId\":" + id + ",\"paymentNumber\":\"PAY-" + id
                + "\",\"amount\":350000,\"method\":\"QRIS\",\"status\":\""
                + status + "\",\"providerRef\":\"mp_abc\","
                + (withCheckout ? "\"checkoutUrl\":\"http://pay.test/checkout/mp_abc\"," : "")
                + "\"expiresAt\":\"2099-01-01T10:15:00\",\"booking\":" + booking(5, "PENDING_PAYMENT", "2027-01-09")
                + "}";
    }

    @Test
    void testCatalogIsOpenToVisitorsAndFiltersAndSorts() throws Exception {
        mvc.perform(get("/paket"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("2 paket aktif di 2 tempat latihan")))
                .andExpect(content().string(containsString("Rp150.000")))
                .andExpect(content().string(containsString("/me/booking/baru?packageId=1")));
        mvc.perform(get("/paket").param("sport", "surf"))
                .andExpect(content().string(containsString("Surfing pemula")))
                .andExpect(content().string(not(containsString("Skateboard dasar"))));
        mvc.perform(get("/paket").param("city", "Jakarta Selatan"))
                .andExpect(content().string(containsString("Skateboard dasar")))
                .andExpect(content().string(not(containsString("Surfing pemula"))));
        String cheapestFirst =
                mvc.perform(get("/paket")).andReturn().getResponse().getContentAsString();
        org.junit.jupiter.api.Assertions.assertTrue(
                cheapestFirst.indexOf("Skateboard dasar") < cheapestFirst.indexOf("Surfing pemula"));
        String byRating = mvc.perform(get("/paket").param("sort", "rating"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        org.junit.jupiter.api.Assertions.assertTrue(
                byRating.indexOf("Surfing pemula") < byRating.indexOf("Skateboard dasar"));
    }

    @Test
    void testAdminDoesNotSeeTheOrderButton() throws Exception {
        mvc.perform(get("/paket").session(login("admin")))
                .andExpect(content().string(not(containsString("/me/booking/baru?packageId=1"))));
    }

    @Test
    void testVisitorWhoWantsToBookComesBackAfterLogin() throws Exception {
        MockHttpSession session = (MockHttpSession) mvc.perform(get("/me/booking/baru?packageId=1"))
                .andExpect(redirectedUrl("http://localhost/login"))
                .andReturn()
                .getRequest()
                .getSession();

        mvc.perform(post("/login/demo")
                        .session(session)
                        .param("username", "customer")
                        .param("password", "demo")
                        .with(csrf()))
                .andExpect(redirectedUrl("/me/booking/baru?packageId=1"));
    }

    @Test
    void testSavedPageOfAnotherRoleIsIgnoredAfterLogin() throws Exception {
        MockHttpSession session = (MockHttpSession)
                mvc.perform(get("/me/booking")).andReturn().getRequest().getSession();

        mvc.perform(post("/login/demo")
                        .session(session)
                        .param("username", "admin")
                        .param("password", "demo")
                        .with(csrf()))
                .andExpect(redirectedUrl("/admin"));
    }

    @Test
    void testTicketsAreGroupedInTabs() throws Exception {
        when(backend.get("/booking/getAll"))
                .thenReturn(read("{\"booking\":[" + booking(1, "CONFIRMED", "2027-01-10") + ","
                        + booking(2, "PENDING_PAYMENT", "2027-01-09") + "," + booking(3, "COMPLETED", "2026-12-01")
                        + "," + booking(4, "EXPIRED", "2026-12-02") + "]}"));

        String upcoming = mvc.perform(get("/me/booking").session(raka))
                .andExpect(content().string(containsString("Akan datang (2)")))
                .andExpect(content().string(containsString("Selesai (1)")))
                .andExpect(content().string(containsString("Dibatalkan (1)")))
                .andReturn()
                .getResponse()
                .getContentAsString();
        org.junit.jupiter.api.Assertions.assertTrue(
                upcoming.indexOf("BKG-20270109-0002") < upcoming.indexOf("BKG-20270109-0001"));
        org.junit.jupiter.api.Assertions.assertFalse(upcoming.contains("BKG-20270109-0003"));
        mvc.perform(get("/me/booking").param("tab", "done").session(raka))
                .andExpect(content().string(containsString("BKG-20270109-0003")))
                .andExpect(content().string(not(containsString("BKG-20270109-0001"))));
        mvc.perform(get("/me/booking").param("tab", "cancelled").session(raka))
                .andExpect(content().string(containsString("Kedaluwarsa")));
    }

    @Test
    void testPaidTicketCountsDownToTheSessionAndLinksToTheMap() throws Exception {
        when(backend.get("/booking/getAll"))
                .thenReturn(read("{\"booking\":[" + booking(1, "CONFIRMED", "2099-01-10") + "]}"));
        when(backend.get("/booking/getById/1"))
                .thenReturn(read("{\"booking\":[" + booking(1, "CONFIRMED", "2099-01-10") + "]}"));
        when(backend.get("/payment/getAll")).thenReturn(read("{\"payment\":[]}"));
        String mapsSearch = "https://www.google.com/maps/search/?api=1&amp;query=Pantai+Batu+Bolong%2C+Badung";

        mvc.perform(get("/me/booking").session(raka))
                .andExpect(content().string(containsString("data-seconds-to-start=\"")))
                .andExpect(content().string(containsString(mapsSearch)));
        mvc.perform(get("/me/booking/1").session(raka))
                .andExpect(content().string(containsString("Latihan mulai dalam")))
                .andExpect(content().string(containsString(mapsSearch)))
                .andExpect(content().string(not(containsString("Peserta"))));
    }

    @Test
    void testNewBookingShowsTheHoursAndWarnsWhenThePhoneIsMissing() throws Exception {
        when(backend.get("/booking/slots?packageId=1&date=2027-01-21"))
                .thenReturn(read("{\"slot\":[{\"startTime\":\"06:00\",\"endTime\":\"07:30\",\"available\":true},"
                        + "{\"startTime\":\"06:30\",\"endTime\":\"08:00\",\"available\":false}]}"));

        mvc.perform(get("/me/booking/baru")
                        .param("packageId", "1")
                        .param("date", "2027-01-21")
                        .session(raka))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Surfing pemula")))
                .andExpect(content().string(containsString("value=\"06:00\"")))
                .andExpect(content().string(containsString("value=\"06:30\" disabled=\"disabled\"")))
                .andExpect(content().string(not(containsString("profilmu"))));

        when(backend.get("/customer/getById/1"))
                .thenReturn(read(
                        "{\"customer\":[{\"customerId\":1,\"customerName\":\"Raka\",\"email\":\"r@example.com\"}]}"));
        mvc.perform(get("/me/booking/baru").param("packageId", "1").session(raka))
                .andExpect(content().string(containsString("name=\"phoneNumber\"")))
                .andExpect(content().string(containsString("profilmu")))
                .andExpect(content().string(containsString("Hari latihan coach: Sen.")))
                .andExpect(content().string(containsString(">libur<")))
                .andExpect(content().string(containsString(">buka<")))
                .andExpect(content().string(containsString("Pilih hari dulu")));
    }

    @Test
    void testNewBookingIntroducesTheCoachAndTheVenueWithAMap() throws Exception {
        mvc.perform(get("/me/booking/baru").param("packageId", "1").session(raka))
                .andExpect(content().string(containsString("Surfer lokal Canggu")))
                .andExpect(content().string(containsString("Rating 4,9")))
                .andExpect(content().string(containsString("8 tahun melatih")))
                .andExpect(content().string(containsString("Buka 05:30 sampai 18:00")))
                .andExpect(content().string(containsString("data-lat=\"-8.659\"")))
                .andExpect(content().string(containsString("venue-map.js")))
                .andExpect(content()
                        .string(containsString(
                                "https://www.google.com/maps/dir/?api=1&amp;destination=-8.659,115.13")));

        when(backend.get("/venue/getById/1")).thenThrow(new BackendException(503, "down"));
        mvc.perform(get("/me/booking/baru").param("packageId", "1").session(raka))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Surfer lokal Canggu")))
                .andExpect(content().string(not(containsString("venue-map.js"))));
    }

    @Test
    void testHoursOfOneDayComeAsAFragmentAndExplainAnEmptyDay() throws Exception {
        when(backend.get("/booking/slots?packageId=1&date=2027-01-21")).thenReturn(read("{\"slot\":[]}"));
        when(backend.get("/booking/slots?packageId=1&date=2027-01-18"))
                .thenReturn(read("{\"slot\":[{\"startTime\":\"06:00\",\"endTime\":\"07:30\",\"available\":false}]}"));

        mvc.perform(get("/me/booking/baru/jam")
                        .param("packageId", "1")
                        .param("date", "2027-01-21")
                        .session(raka))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("<html"))))
                .andExpect(content().string(containsString("Coach tidak latihan di hari ini")))
                .andExpect(content().string(containsString("Pilih hari yang buka: Sen.")));
        mvc.perform(get("/me/booking/baru/jam")
                        .param("packageId", "1")
                        .param("date", "2027-01-18")
                        .session(raka))
                .andExpect(content().string(containsString("Semua jam di hari ini sudah terisi")));
    }

    @Test
    void testPhoneTypedOnTheBookingFormIsSavedBeforeBooking() throws Exception {
        when(backend.post(eq("/booking/add"), any()))
                .thenReturn(read("{\"booking\":[" + booking(7, "PENDING_PAYMENT", "2027-01-21") + "]}"));

        mvc.perform(post("/me/booking/simpan")
                        .session(raka)
                        .with(csrf())
                        .param("packageId", "1")
                        .param("date", "2027-01-21")
                        .param("startTime", "06:00")
                        .param("participants", "1")
                        .param("phoneNumber", " 081377778888 "))
                .andExpect(redirectedUrl("/me/booking/7"));

        ArgumentCaptor<Map<String, Object>> profile = ArgumentCaptor.captor();
        verify(backend).put(eq("/customer/update/1"), profile.capture());
        assertEquals("081377778888", profile.getValue().get("phoneNumber"));
        assertEquals("raka.pratama@example.com", profile.getValue().get("email"));
    }

    @Test
    void testBookingIsMadeWithoutACustomerInTheBody() throws Exception {
        when(backend.post(eq("/booking/add"), any()))
                .thenReturn(read("{\"booking\":[" + booking(7, "PENDING_PAYMENT", "2027-01-21") + "]}"));

        mvc.perform(post("/me/booking/simpan")
                        .session(raka)
                        .with(csrf())
                        .param("packageId", "1")
                        .param("date", "2027-01-21")
                        .param("startTime", "06:00")
                        .param("participants", "1"))
                .andExpect(redirectedUrl("/me/booking/7"));

        ArgumentCaptor<Map<String, Object>> body = ArgumentCaptor.captor();
        verify(backend).post(eq("/booking/add"), body.capture());
        org.junit.jupiter.api.Assertions.assertFalse(body.getValue().containsKey("customer"));
        assertEquals(Map.of("packageId", 1L), body.getValue().get("trainingPackage"));
    }

    @Test
    void testRefusedBookingGoesBackToTheDayWithTheReason() throws Exception {
        when(backend.post(eq("/booking/add"), any()))
                .thenThrow(new BackendException(400, "Fill in a phone number in the profile before booking"));

        mvc.perform(post("/me/booking/simpan")
                        .session(raka)
                        .with(csrf())
                        .param("packageId", "1")
                        .param("date", "2027-01-21")
                        .param("startTime", "06:00")
                        .param("participants", "1"))
                .andExpect(redirectedUrl("/me/booking/baru?packageId=1&date=2027-01-21"))
                .andExpect(flash().attribute("error", "Fill in a phone number in the profile before booking"));
    }

    @Test
    void testBillOfAnUnpaidBookingLinksToMockpayWithACountdown() throws Exception {
        when(backend.get("/booking/getById/5"))
                .thenReturn(read("{\"booking\":[" + booking(5, "PENDING_PAYMENT", "2027-01-09") + "]}"));
        when(backend.get("/payment/getAll")).thenReturn(read("{\"payment\":[" + payment(3, "PENDING", true) + "]}"));

        mvc.perform(get("/me/booking/5").session(raka))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"http://pay.test/checkout/mp_abc\"")))
                .andExpect(content().string(containsString("data-seconds-left=")))
                .andExpect(content().string(containsString("Rp350.000")))
                .andExpect(content().string(containsString("Batalkan booking")))
                .andExpect(content().string(containsString("Cek status")));
    }

    @Test
    void testBillWithoutAnOpenPaymentOffersTheMethods() throws Exception {
        when(backend.get("/booking/getById/5"))
                .thenReturn(read("{\"booking\":[" + booking(5, "PENDING_PAYMENT", "2027-01-09") + "]}"));
        when(backend.get("/payment/getAll")).thenReturn(read("{\"payment\":[" + payment(3, "FAILED", true) + "]}"));

        mvc.perform(get("/me/booking/5").session(raka))
                .andExpect(content().string(containsString("name=\"method\" value=\"VA\"")))
                .andExpect(content().string(not(containsString("data-seconds-left="))));
    }

    @Test
    void testPaidAndEndedBookingsOfferNoPaymentActions() throws Exception {
        when(backend.get("/payment/getAll")).thenReturn(read("{\"payment\":[]}"));
        when(backend.get("/booking/getById/5"))
                .thenReturn(read("{\"booking\":[" + booking(5, "CONFIRMED", "2027-01-09") + "]}"));
        mvc.perform(get("/me/booking/5").session(raka))
                .andExpect(content().string(containsString("Pembayaran diterima")))
                .andExpect(content().string(not(containsString("Batalkan booking"))))
                .andExpect(content().string(not(containsString("Bayar di MockPay"))));

        when(backend.get("/booking/getById/6"))
                .thenReturn(read("{\"booking\":[" + booking(6, "EXPIRED", "2027-01-09") + "]}"));
        mvc.perform(get("/me/booking/6").session(raka))
                .andExpect(content().string(containsString("Waktu pembayaran habis")))
                .andExpect(content().string(not(containsString("Bayar di MockPay"))));
    }

    @Test
    void testPayGoesToTheCheckoutPageOfTheGateway() throws Exception {
        when(backend.post(eq("/payment/add"), any()))
                .thenReturn(read("{\"payment\":[" + payment(3, "PENDING", true) + "]}"));

        mvc.perform(post("/me/booking/5/bayar").session(raka).with(csrf()).param("method", "VA"))
                .andExpect(redirectedUrl("http://pay.test/checkout/mp_abc"));

        ArgumentCaptor<Map<String, Object>> body = ArgumentCaptor.captor();
        verify(backend).post(eq("/payment/add"), body.capture());
        assertEquals(Map.of("bookingId", 5L), body.getValue().get("booking"));
        assertEquals("VA", body.getValue().get("method"));
    }

    @Test
    void testPayWithoutACheckoutPageStaysOnTheBill() throws Exception {
        when(backend.post(eq("/payment/add"), any()))
                .thenReturn(read("{\"payment\":[" + payment(3, "PENDING", false) + "]}"));

        mvc.perform(post("/me/booking/5/bayar").session(raka).with(csrf()))
                .andExpect(redirectedUrl("/me/booking/5"))
                .andExpect(flash().attribute("error", "Halaman bayar belum siap. Coba lagi sebentar lagi."));
    }

    @Test
    void testCheckStatusAndCancel() throws Exception {
        when(backend.post("/payment/checkStatus/3", null))
                .thenReturn(read("{\"payment\":[" + payment(3, "PAID", true) + "]}"));
        mvc.perform(post("/me/booking/5/cek").session(raka).with(csrf()).param("paymentId", "3"))
                .andExpect(redirectedUrl("/me/booking/5"))
                .andExpect(flash().attribute("notice", "Pembayaran diterima. Booking terkonfirmasi."));

        mvc.perform(post("/me/booking/5/batal").session(raka).with(csrf()).param("reason", "ganti jadwal"))
                .andExpect(flash().attribute("notice", "Booking dibatalkan"));
        verify(backend).put("/booking/updateStatus/5?status=CANCELLED&reason=ganti%20jadwal", null);
    }

    @Test
    void testProfileKeepsTheEmailItWasLoadedWith() throws Exception {
        mvc.perform(get("/me/profil").session(raka))
                .andExpect(content().string(containsString("raka.pratama@example.com")))
                .andExpect(content().string(containsString("CUS-0001")));

        mvc.perform(post("/me/profil")
                        .session(raka)
                        .with(csrf())
                        .param("customerName", "Raka P")
                        .param("email", "attacker@example.com")
                        .param("phoneNumber", "081300000001")
                        .param("customerNumber", "CUS-9999"))
                .andExpect(redirectedUrl("/me/profil"))
                .andExpect(flash().attribute("notice", "Profil disimpan"));

        ArgumentCaptor<Map<String, Object>> body = ArgumentCaptor.captor();
        verify(backend).put(eq("/customer/update/1"), body.capture());
        assertEquals("raka.pratama@example.com", body.getValue().get("email"));
        org.junit.jupiter.api.Assertions.assertFalse(body.getValue().containsKey("customerNumber"));
    }

    @Test
    void testOnlyCustomersOpenTheirArea() throws Exception {
        for (String url : new String[] {"/me/booking", "/me/booking/baru?packageId=1", "/me/booking/5", "/me/profil"}) {
            mvc.perform(get(url).session(login("coach"))).andExpect(status().isForbidden());
            mvc.perform(get(url).session(login("admin"))).andExpect(status().isForbidden());
        }
        mvc.perform(post("/me/booking/5/bayar").session(login("coach")).with(csrf()))
                .andExpect(status().isForbidden());
        verify(backend, never()).post(eq("/payment/add"), any());
    }
}
