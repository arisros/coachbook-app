package com.coachbook.frontend.web;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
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

import com.coachbook.frontend.client.BackendClient;
import com.coachbook.frontend.client.BackendException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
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
class AdminPagesTest {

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
        when(backend.get("/package/getAll"))
                .thenReturn(
                        json.readTree(
                                "{\"trainingPackage\":["
                                        + "{\"sport\":{\"sportId\":1,\"icon\":\"surf\"},\"coach\":{\"coachId\":1},\"venue\":{\"venueId\":1}},"
                                        + "{\"sport\":{\"sportId\":1,\"icon\":\"surf\"},\"coach\":{\"coachId\":1},\"venue\":{\"venueId\":1}}]}"));
        when(backend.get("/sport/getAll"))
                .thenReturn(
                        json.readTree("{\"sport\":[{\"sportId\":1,\"sportName\":\"Surfing\",\"category\":\"OUTDOOR\","
                                + "\"minPlayers\":1,\"maxPlayers\":2,\"active\":true,\"themeColor\":\"#19C3CF\",\"icon\":\"surf\"},"
                                + "{\"sportId\":2,\"sportName\":\"Renang\",\"category\":\"INDOOR\",\"minPlayers\":1,"
                                + "\"maxPlayers\":3,\"active\":false,\"themeColor\":\"#7AA0FF\",\"icon\":\"swim\"}]}"));
        when(backend.get("/venue/getAll"))
                .thenReturn(json.readTree(
                        "{\"venue\":[{\"venueId\":1,\"venueName\":\"Pantai Batu Bolong\",\"address\":\"Canggu\","
                                + "\"city\":\"Badung\",\"latitude\":-8.659,\"longitude\":115.1302,\"courtCount\":1,"
                                + "\"openTime\":\"05:30\",\"closeTime\":\"18:00\"},{\"venueId\":2,\"venueName\":\"Arena Cibubur\","
                                + "\"address\":\"Jl. 5\",\"city\":\"Jakarta Timur\",\"courtCount\":2,\"openTime\":\"07:00\","
                                + "\"closeTime\":\"22:00\"}]}"));
        when(backend.get("/coach/getAll"))
                .thenReturn(
                        json.readTree(
                                "{\"coach\":[{\"coachId\":1,\"coachName\":\"Coach Made\",\"email\":\"made@example.com\","
                                        + "\"experienceYears\":8,\"rating\":4.9,\"active\":true},{\"coachId\":5,\"coachName\":\"Coach Rendy\","
                                        + "\"email\":\"rendy@example.com\",\"experienceYears\":3,\"rating\":4.5,\"active\":true}]}"));
        when(backend.get("/coach/1/availability"))
                .thenReturn(json.readTree(
                        "{\"availability\":[{\"dayOfWeek\":1,\"startTime\":\"06:00\",\"endTime\":\"11:00\"}]}"));
        when(backend.get("/coach/5/availability")).thenReturn(json.readTree("{\"availability\":[]}"));
        when(backend.get("/customer/getAll"))
                .thenReturn(json.readTree("{\"customer\":[{\"customerId\":1,\"customerNumber\":\"CUS-0001\","
                        + "\"customerName\":\"Raka Pratama\",\"email\":\"raka@example.com\",\"phoneNumber\":\"0813\"},"
                        + "{\"customerId\":2,\"customerNumber\":\"CUS-0002\",\"customerName\":\"Nadia Putri\","
                        + "\"email\":\"nadia@example.com\"}]}"));
        when(backend.get("/booking/getAll"))
                .thenReturn(json.readTree(
                        "{\"booking\":[{\"customer\":{\"customerId\":1}},{\"customer\":{\"customerId\":1}}]}"));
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

    @Test
    void testOnlyAdminOpensTheMasterPages() throws Exception {
        for (String page : new String[] {"sport", "venue", "coach", "customer"}) {
            mvc.perform(get("/admin/" + page).session(login("customer"))).andExpect(status().isForbidden());
            mvc.perform(get("/admin/" + page + "/baru").session(login("coach"))).andExpect(status().isForbidden());
            mvc.perform(post("/admin/" + page + "/1/hapus")
                            .session(login("customer"))
                            .with(csrf()))
                    .andExpect(status().isForbidden());
        }
        verifyNoMoreInteractions(backend);
    }

    @Test
    void testSportListShowsPackageCountsAndSearches() throws Exception {
        mvc.perform(get("/admin/sport").session(admin))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Surfing")))
                .andExpect(content().string(containsString("Renang")))
                .andExpect(content().string(containsString("Nonaktif")));
        mvc.perform(get("/admin/sport").param("q", "ren").session(admin))
                .andExpect(content().string(containsString("Renang")))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("Surfing"))));
    }

    @Test
    void testNewSportIsSentWithoutIdAndAnUncheckedBoxMeansInactive() throws Exception {
        mvc.perform(post("/admin/sport/simpan")
                        .session(admin)
                        .with(csrf())
                        .param("sportName", "Panahan")
                        .param("category", "OUTDOOR")
                        .param("minPlayers", "1")
                        .param("maxPlayers", "4")
                        .param("themeColor", "#FFD23F")
                        .param("icon", "skate"))
                .andExpect(redirectedUrl("/admin/sport"))
                .andExpect(flash().attribute("notice", "Olahraga Panahan berhasil disimpan"));

        ArgumentCaptor<Map<String, Object>> body = ArgumentCaptor.captor();
        verify(backend).post(eq("/sport/add"), body.capture());
        assertEqualsBody(body.getValue(), "sportName", "Panahan");
        assertEqualsBody(body.getValue(), "active", false);
        org.junit.jupiter.api.Assertions.assertFalse(body.getValue().containsKey("sportId"));
    }

    @Test
    void testExistingSportIsUpdatedByIdInThePath() throws Exception {
        mvc.perform(post("/admin/sport/simpan")
                        .session(admin)
                        .with(csrf())
                        .param("sportId", "1")
                        .param("sportName", "Surfing")
                        .param("category", "OUTDOOR")
                        .param("minPlayers", "1")
                        .param("maxPlayers", "2")
                        .param("active", "true")
                        .param("themeColor", "#19C3CF")
                        .param("icon", "surf"))
                .andExpect(redirectedUrl("/admin/sport"));

        verify(backend).put(eq("/sport/update/1"), any());
    }

    @Test
    void testBackendRefusalReopensTheFormWithTheTypedValues() throws Exception {
        when(backend.post(eq("/sport/add"), any()))
                .thenThrow(new BackendException(400, "Field themeColor is too dark for the dark text on it"));

        mvc.perform(post("/admin/sport/simpan")
                        .session(admin)
                        .with(csrf())
                        .param("sportName", "Gelap")
                        .param("category", "OUTDOOR")
                        .param("minPlayers", "1")
                        .param("maxPlayers", "2")
                        .param("themeColor", "#111111")
                        .param("icon", "skate"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("too dark")))
                .andExpect(content().string(containsString("value=\"Gelap\"")))
                .andExpect(content().string(containsString("Simpan olahraga")));
    }

    @Test
    void testDeleteSuccessAndRefusal() throws Exception {
        mvc.perform(post("/admin/sport/2/hapus").session(admin).with(csrf()))
                .andExpect(redirectedUrl("/admin/sport"))
                .andExpect(flash().attribute("notice", "Olahraga berhasil dihapus"));
        verify(backend).delete("/sport/deleteById/2");

        when(backend.delete("/sport/deleteById/1"))
                .thenThrow(new BackendException(400, "Sport Surfing is still used by 2 packages"));
        mvc.perform(post("/admin/sport/1/hapus").session(admin).with(csrf()))
                .andExpect(flash().attribute("error", "Sport Surfing is still used by 2 packages"));
    }

    @Test
    void testDeleteNeedsACsrfToken() throws Exception {
        mvc.perform(post("/admin/sport/2/hapus").session(admin)).andExpect(status().isForbidden());
        verify(backend, never()).delete(any());
    }

    @Test
    void testRefusalFlashIsShownOnTheList() throws Exception {
        mvc.perform(get("/admin/sport").session(admin).flashAttr("error", "Sport Surfing is still used by 2 packages"))
                .andExpect(content().string(containsString("Sport Surfing is still used by 2 packages")));
    }

    @Test
    void testVenueListMarksAMissingCoordinateAndFiltersByCity() throws Exception {
        mvc.perform(get("/admin/venue").session(admin))
                .andExpect(content().string(containsString("belum diisi")))
                .andExpect(content().string(containsString("-8.6590, 115.1302")));
        mvc.perform(get("/admin/venue").param("city", "Badung").session(admin))
                .andExpect(content().string(containsString("Pantai Batu Bolong")))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("Arena Cibubur"))));
    }

    @Test
    void testNewVenueFormOffersAPlaceSearchAndAMapPicker() throws Exception {
        mvc.perform(get("/admin/venue/baru").session(admin))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"placeSearch\"")))
                .andExpect(content().string(containsString("id=\"venuePicker\"")))
                .andExpect(content().string(containsString("/js/venue-picker.js")));
    }

    @Test
    void testVenueFormLeavesOutEmptyCoordinates() throws Exception {
        mvc.perform(post("/admin/venue/simpan")
                        .session(admin)
                        .with(csrf())
                        .param("venueName", "Uji")
                        .param("address", "Jl. 1")
                        .param("city", "Bogor")
                        .param("phoneNumber", "0211234567")
                        .param("courtCount", "2")
                        .param("openTime", "07:00")
                        .param("closeTime", "21:00")
                        .param("latitude", "")
                        .param("longitude", ""))
                .andExpect(redirectedUrl("/admin/venue"));

        ArgumentCaptor<Map<String, Object>> body = ArgumentCaptor.captor();
        verify(backend).post(eq("/venue/add"), body.capture());
        org.junit.jupiter.api.Assertions.assertFalse(body.getValue().containsKey("latitude"));
        assertEqualsBody(body.getValue(), "courtCount", 2);
    }

    @Test
    void testCoachListFlagsACoachWithoutASchedule() throws Exception {
        mvc.perform(get("/admin/coach").session(admin))
                .andExpect(content().string(containsString("Sen")))
                .andExpect(content().string(containsString("Belum ada jadwal")))
                .andExpect(content().string(containsString("Surf")));
    }

    @Test
    void testCoachFormShowsTheWeekAsText() throws Exception {
        when(backend.get("/coach/getById/1"))
                .thenReturn(json.readTree(
                        "{\"coach\":[{\"coachId\":1,\"coachName\":\"Coach Made\",\"email\":\"made@example.com\","
                                + "\"phoneNumber\":\"0812\",\"experienceYears\":8,\"rating\":4.9,\"active\":true}]}"));

        mvc.perform(get("/admin/coach/1/ubah").session(admin))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("value=\"06:00-11:00\"")))
                .andExpect(content().string(containsString("Coach Made")));
    }

    @Test
    void testNewCoachSavesTheCoachThenTheWeek() throws Exception {
        when(backend.get("/coach/getAll"))
                .thenReturn(json.readTree(
                        "{\"coach\":[{\"coachId\":9,\"coachName\":\"Coach Uji\",\"email\":\"uji@example.com\"}]}"));

        mvc.perform(post("/admin/coach/simpan")
                        .session(admin)
                        .with(csrf())
                        .param("coachName", "Coach Uji")
                        .param("email", "Uji@Example.com")
                        .param("phoneNumber", "081200000099")
                        .param("experienceYears", "3")
                        .param("rating", "4.2")
                        .param("active", "true")
                        .param("hours", "06:00-09:00, 15:00-17:00", "", "08:00-10:00", "", "", "", ""))
                .andExpect(redirectedUrl("/admin/coach"));

        verify(backend).post(eq("/coach/add"), any());
        ArgumentCaptor<List<Map<String, Object>>> week = ArgumentCaptor.captor();
        verify(backend).put(eq("/coach/9/availability"), week.capture());
        org.junit.jupiter.api.Assertions.assertEquals(3, week.getValue().size());
    }

    @Test
    void testRefusedWeekReopensTheSavedCoachWithTheTypedHours() throws Exception {
        when(backend.get("/coach/getAll"))
                .thenReturn(json.readTree(
                        "{\"coach\":[{\"coachId\":9,\"coachName\":\"Coach Uji\",\"email\":\"uji@example.com\"}]}"));
        when(backend.put(eq("/coach/9/availability"), anyList()))
                .thenThrow(new BackendException(400, "08:00-10:00 overlaps 06:00-09:00 on Monday"));

        mvc.perform(post("/admin/coach/simpan")
                        .session(admin)
                        .with(csrf())
                        .param("coachName", "Coach Uji")
                        .param("email", "uji@example.com")
                        .param("phoneNumber", "081200000099")
                        .param("experienceYears", "3")
                        .param("rating", "4.2")
                        .param("hours", "06:00-09:00, 08:00-10:00", "", "", "", "", "", ""))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("overlaps 06:00-09:00 on Monday")))
                .andExpect(content().string(containsString("name=\"coachId\" value=\"9\"")))
                .andExpect(content().string(containsString("value=\"06:00-09:00, 08:00-10:00\"")));
    }

    @Test
    void testMalformedHoursNeverReachTheBackend() throws Exception {
        mvc.perform(post("/admin/coach/simpan")
                        .session(admin)
                        .with(csrf())
                        .param("coachName", "X")
                        .param("email", "x@example.com")
                        .param("phoneNumber", "081200000097")
                        .param("experienceYears", "1")
                        .param("rating", "4")
                        .param("hours", "pagi", "", "", "", "", "", ""))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Senin: &quot;pagi&quot; bukan jam yang benar")));

        verify(backend, never()).post(eq("/coach/add"), any());
    }

    @Test
    void testCustomerListCountsBookingsAndFlagsAMissingPhone() throws Exception {
        mvc.perform(get("/admin/customer").session(admin))
                .andExpect(content().string(containsString("CUS-0001")))
                .andExpect(content().string(containsString("Belum diisi")));
    }

    @Test
    void testCustomerNumberIsNeverSentBack() throws Exception {
        mvc.perform(post("/admin/customer/simpan")
                        .session(admin)
                        .with(csrf())
                        .param("customerId", "1")
                        .param("customerNumber", "CUS-0099")
                        .param("customerName", "Raka Pratama")
                        .param("email", "raka@example.com"))
                .andExpect(redirectedUrl("/admin/customer"));

        ArgumentCaptor<Map<String, Object>> body = ArgumentCaptor.captor();
        verify(backend).put(eq("/customer/update/1"), body.capture());
        org.junit.jupiter.api.Assertions.assertFalse(body.getValue().containsKey("customerNumber"));
    }

    private static void assertEqualsBody(Map<String, Object> body, String key, Object expected) {
        org.junit.jupiter.api.Assertions.assertEquals(expected, body.get(key));
    }
}
