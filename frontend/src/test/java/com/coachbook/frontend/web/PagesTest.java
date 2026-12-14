package com.coachbook.frontend.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.coachbook.frontend.backend.BackendClient;
import com.coachbook.frontend.backend.BackendException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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
class PagesTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    @MockitoBean
    private BackendClient backend;

    @BeforeEach
    void stubBackend() throws Exception {
        when(backend.get("/sport/getAll"))
                .thenReturn(
                        read("{\"sport\":[{\"sportId\":1,\"sportName\":\"Surfing\",\"icon\":\"surf\",\"active\":true},"
                                + "{\"sportId\":2,\"sportName\":\"Skateboard\",\"icon\":\"skate\",\"active\":true}]}"));
        when(backend.get("/package/getAll?activeOnly=true"))
                .thenReturn(read("{\"trainingPackage\":["
                        + "{\"sport\":{\"sportId\":1},\"coach\":{\"coachId\":1}},"
                        + "{\"sport\":{\"sportId\":1},\"coach\":{\"coachId\":1}},"
                        + "{\"sport\":{\"sportId\":1},\"coach\":{\"coachId\":2}},"
                        + "{\"sport\":{\"sportId\":2},\"coach\":{\"coachId\":3}}]}"));
        when(backend.get("/coach/1/availability")).thenReturn(read("{\"availability\":[]}"));
        when(backend.get("/venue/getAll")).thenReturn(read("{\"venue\":[{},{},{}]}"));
        when(backend.get("/coach/getAll")).thenReturn(read("{\"coach\":[{},{}]}"));
        when(backend.get("/customer/getAll")).thenReturn(read("{\"customer\":[{},{},{},{},{}]}"));
        when(backend.get("/package/getAll")).thenReturn(read("{\"trainingPackage\":[{},{}]}"));
        when(backend.get("/booking/getAll"))
                .thenReturn(read("{\"booking\":["
                        + "{\"bookingId\":1,\"bookingNumber\":\"BKG-20270109-0001\",\"bookingDate\":\"2027-01-09\","
                        + "\"startTime\":\"07:00\",\"endTime\":\"08:30\",\"status\":\"PENDING_PAYMENT\","
                        + "\"trainingPackage\":{\"packageId\":1,\"packageName\":\"Surfing pemula\"},"
                        + "\"coach\":{\"coachName\":\"Coach Made\"},\"venue\":{\"venueName\":\"Pantai\"}},"
                        + "{\"bookingId\":2,\"bookingNumber\":\"BKG-20270110-0002\",\"bookingDate\":\"2027-01-10\","
                        + "\"startTime\":\"09:00\",\"endTime\":\"10:00\",\"status\":\"CONFIRMED\","
                        + "\"trainingPackage\":{\"packageId\":4,\"packageName\":\"Skateboard dasar\"},"
                        + "\"coach\":{\"coachName\":\"Coach Dimas\"},\"venue\":{\"venueName\":\"Skatepark\"}}]}"));
        when(backend.get("/payment/getAll?status=REFUND_DUE")).thenReturn(read("{\"payment\":[{}]}"));
    }

    private JsonNode read(String text) throws Exception {
        return json.readTree(text);
    }

    private MockHttpSession loginAs(String account) throws Exception {
        MockHttpSession session = (MockHttpSession) mvc.perform(post("/login/demo")
                        .param("username", account)
                        .param("password", "demo")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andReturn()
                .getRequest()
                .getSession();
        return session;
    }

    @Test
    void testHomeShowsTheCatalogFromTheBackend() throws Exception {
        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Latihan bareng coach")))
                .andExpect(content().string(containsString("Surfing")))
                .andExpect(content().string(containsString("3 paket, 2 coach")))
                .andExpect(content().string(containsString("1 paket, 1 coach")))
                .andExpect(content().string(containsString("Masuk")));
    }

    @Test
    void testHomeStillOpensWhenTheBackendIsDown() throws Exception {
        when(backend.get(anyString())).thenThrow(new BackendException(503, "The backend cannot be reached"));

        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("The backend cannot be reached")));
    }

    @Test
    void testProtectedAreasSendVisitorsToLogin() throws Exception {
        for (String url : new String[] {"/admin", "/me/booking", "/coach/jadwal"}) {
            mvc.perform(get(url)).andExpect(status().is3xxRedirection()).andExpect(redirectedUrlPattern("**/login"));
        }
    }

    @Test
    void testLoginPageHasTheModePickerAndDemoAccounts() throws Exception {
        mvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Pelanggan")))
                .andExpect(content().string(containsString("Coach")))
                .andExpect(content().string(containsString("Mode demo")))
                .andExpect(content().string(containsString("belum dikonfigurasi")));
    }

    @Test
    void testGoogleNotConfiguredExplainsInsteadOfRedirecting() throws Exception {
        MockHttpSession session =
                (MockHttpSession) mvc.perform(get("/login/start").param("mode", "coach"))
                        .andExpect(redirectedUrl("/login"))
                        .andReturn()
                        .getRequest()
                        .getSession();

        mvc.perform(get("/login").session(session))
                .andExpect(content().string(containsString("isi GOOGLE_CLIENT_ID")))
                .andExpect(content().string(containsString("value=\"coach\" checked=\"checked\"")));
        mvc.perform(get("/login").session(session))
                .andExpect(content().string(not(containsString("isi GOOGLE_CLIENT_ID"))));
    }

    @Test
    void testEachDemoAccountLandsOnItsOwnHome() throws Exception {
        for (String[] account :
                new String[][] {{"admin", "/admin"}, {"coach", "/coach/jadwal"}, {"customer", "/me/booking"}}) {
            mvc.perform(post("/login/demo")
                            .param("username", account[0])
                            .param("password", "demo")
                            .with(csrf()))
                    .andExpect(redirectedUrl(account[1]));
        }
    }

    @Test
    void testWrongDemoPasswordGoesBackToLoginWithAReason() throws Exception {
        MockHttpSession session = (MockHttpSession) mvc.perform(post("/login/demo")
                        .param("username", "admin")
                        .param("password", "wrong")
                        .with(csrf()))
                .andExpect(redirectedUrl("/login"))
                .andReturn()
                .getRequest()
                .getSession();

        mvc.perform(get("/login").session(session)).andExpect(content().string(containsString("Masuk gagal")));
    }

    @Test
    void testAdminSeesTheDashboardWithBackendNumbers() throws Exception {
        mvc.perform(get("/admin").session(loginAs("admin")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Dashboard")))
                .andExpect(content().string(containsString("Pelanggan")))
                .andExpect(content().string(containsString("Menunggu bayar")))
                .andExpect(content().string(containsString("Admin CoachBook")));
    }

    @Test
    void testCustomerAndCoachCannotOpenTheAdminArea() throws Exception {
        mvc.perform(get("/admin").session(loginAs("customer"))).andExpect(status().isForbidden());
        mvc.perform(get("/admin").session(loginAs("coach"))).andExpect(status().isForbidden());
        mvc.perform(get("/me/booking").session(loginAs("coach"))).andExpect(status().isForbidden());
        mvc.perform(get("/coach/jadwal").session(loginAs("customer"))).andExpect(status().isForbidden());
    }

    @Test
    void testCustomerAndCoachLandingPages() throws Exception {
        mvc.perform(get("/me/booking").session(loginAs("customer")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Raka Pratama")))
                .andExpect(content().string(containsString("Keluar")));
        mvc.perform(get("/coach/jadwal").session(loginAs("coach")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Coach Made")));
    }

    @Test
    void testLoggedInPersonOpeningLoginIsSentHome() throws Exception {
        mvc.perform(get("/login").session(loginAs("customer"))).andExpect(redirectedUrl("/me/booking"));
    }

    @Test
    void testLogoutEndsTheSession() throws Exception {
        MockHttpSession session = loginAs("customer");

        mvc.perform(post("/logout").session(session).with(csrf())).andExpect(redirectedUrl("/"));
        mvc.perform(get("/me/booking").session(session)).andExpect(status().is3xxRedirection());
    }

    @Test
    void testLogoutNeedsACsrfToken() throws Exception {
        mvc.perform(post("/logout").session(loginAs("customer"))).andExpect(status().isForbidden());
    }
}
