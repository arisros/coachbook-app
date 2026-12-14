package com.coachbook.frontend.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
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
class CoachAreaTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    @MockitoBean
    private BackendClient backend;

    private MockHttpSession made;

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

    private static String session(long id, String status, String start, String end) {
        return "{\"bookingId\":" + id + ",\"bookingNumber\":\"BKG-20270111-000" + id + "\","
                + "\"customer\":{\"customerId\":1,\"customerName\":\"Raka Pratama\"},"
                + "\"trainingPackage\":{\"packageId\":1,\"packageName\":\"Surfing pemula\"},"
                + "\"coach\":{\"coachId\":1,\"coachName\":\"Coach Made\"},\"venue\":{\"venueName\":\"Pantai\"},"
                + "\"bookingDate\":\"2027-01-11\",\"startTime\":\"" + start + "\",\"endTime\":\"" + end + "\","
                + "\"participants\":1,\"status\":\"" + status + "\",\"notes\":\"butuh papan sewaan\"}";
    }

    @BeforeEach
    void setUp() throws Exception {
        made = login("coach");
        when(backend.get("/booking/getAll"))
                .thenReturn(read("{\"booking\":[" + session(1, "COMPLETED", "07:00", "08:30") + ","
                        + session(2, "CONFIRMED", "10:00", "11:00") + "," + session(3, "CANCELLED", "09:00", "10:00")
                        + "]}"));
        when(backend.get("/coach/1/availability"))
                .thenReturn(
                        read("{\"availability\":[{\"dayOfWeek\":1,\"startTime\":\"06:00\",\"endTime\":\"11:00\"}]}"));
    }

    @Test
    void testScheduleShowsSessionsFreeTimeAndWorkingHours() throws Exception {
        mvc.perform(get("/coach/jadwal").param("date", "2027-01-11").session(made))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Raka Pratama")))
                .andExpect(content().string(containsString("butuh papan sewaan")))
                .andExpect(content().string(containsString("08:30 sampai 10:00 kosong")))
                .andExpect(content().string(containsString("06:00-11:00")))
                .andExpect(content().string(containsString("2 sesi")))
                .andExpect(content().string(not(containsString("BKG-20270111-0003"))));
    }

    @Test
    void testOnlyAConfirmedSessionCanBeMarkedDone() throws Exception {
        String page = mvc.perform(
                        get("/coach/jadwal").param("date", "2027-01-11").session(made))
                .andReturn()
                .getResponse()
                .getContentAsString();

        org.junit.jupiter.api.Assertions.assertTrue(page.contains("/coach/booking/2/selesai"));
        org.junit.jupiter.api.Assertions.assertFalse(page.contains("/coach/booking/1/selesai"));
    }

    @Test
    void testMarkDoneReturnsToTheSameDay() throws Exception {
        mvc.perform(post("/coach/booking/2/selesai").session(made).with(csrf()).param("date", "2027-01-11"))
                .andExpect(redirectedUrl("/coach/jadwal?date=2027-01-11"))
                .andExpect(flash().attribute("notice", "Sesi ditandai selesai"));
        verify(backend).put("/booking/updateStatus/2?status=COMPLETED", null);
    }

    @Test
    void testRefusalIsShown() throws Exception {
        when(backend.put(any(), any()))
                .thenThrow(new BackendException(400, "A session can only be completed after it has started"));

        mvc.perform(post("/coach/booking/2/selesai").session(made).with(csrf()))
                .andExpect(redirectedUrl("/coach/jadwal"))
                .andExpect(flash().attribute("error", "A session can only be completed after it has started"));
    }

    @Test
    void testBadDateFallsBackToToday() throws Exception {
        mvc.perform(get("/coach/jadwal").param("date", "kemarin").session(made)).andExpect(status().isOk());
    }

    @Test
    void testOwnPackagesOnly() throws Exception {
        when(backend.get("/package/getAll"))
                .thenReturn(read("{\"trainingPackage\":["
                        + "{\"packageId\":1,\"coach\":{\"coachId\":1},\"sport\":{\"icon\":\"surf\",\"sportName\":\"Surfing\"},"
                        + "\"venue\":{\"venueName\":\"Pantai\"},\"packageName\":\"Surfing pemula\",\"durationMinutes\":90,"
                        + "\"maxParticipants\":2,\"price\":350000,\"active\":true},"
                        + "{\"packageId\":4,\"coach\":{\"coachId\":3},\"sport\":{\"icon\":\"skate\",\"sportName\":\"Skate\"},"
                        + "\"venue\":{\"venueName\":\"Skatepark\"},\"packageName\":\"Skateboard dasar\",\"durationMinutes\":60,"
                        + "\"maxParticipants\":3,\"price\":150000,\"active\":true}]}"));

        mvc.perform(get("/coach/paket").session(made))
                .andExpect(content().string(containsString("Surfing pemula")))
                .andExpect(content().string(not(containsString("Skateboard dasar"))));
    }

    @Test
    void testOnlyCoachesOpenTheCoachArea() throws Exception {
        mvc.perform(get("/coach/jadwal").session(login("customer"))).andExpect(status().isForbidden());
        mvc.perform(get("/coach/paket").session(login("admin"))).andExpect(status().isForbidden());
        mvc.perform(post("/coach/booking/2/selesai").session(login("customer")).with(csrf()))
                .andExpect(status().isForbidden());
    }
}
