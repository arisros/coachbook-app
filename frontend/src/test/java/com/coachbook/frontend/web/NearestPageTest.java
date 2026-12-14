package com.coachbook.frontend.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("demo")
class NearestPageTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    @MockitoBean
    private BackendClient backend;

    private JsonNode read(String text) throws Exception {
        return json.readTree(text);
    }

    @BeforeEach
    void setUp() throws Exception {
        when(backend.get("/venue/getAll"))
                .thenReturn(
                        read("{\"venue\":[{\"venueId\":4,\"venueName\":\"Arena Kemang\",\"city\":\"Jakarta Selatan\","
                                + "\"latitude\":-6.2615,\"longitude\":106.8131},{\"venueId\":2,\"venueName\":\"Arena Cibubur\","
                                + "\"city\":\"Jakarta Timur\"}]}"));
        when(backend.get("/sport/getAll"))
                .thenReturn(read("{\"sport\":[{\"sportId\":3,\"sportName\":\"Minisoccer\",\"active\":true},"
                        + "{\"sportId\":9,\"sportName\":\"Lama\",\"active\":false}]}"));
    }

    @Test
    void testPageIsOpenToVisitorsAndOnlyOffersVenuesWithACoordinate() throws Exception {
        mvc.perform(get("/coach-terdekat"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Pilih tempat awal")))
                .andExpect(content().string(containsString("value=\"Arena Kemang, Jakarta Selatan\"")))
                .andExpect(content().string(not(containsString("Arena Cibubur"))))
                .andExpect(content().string(containsString("Minisoccer")))
                .andExpect(content().string(not(containsString("Lama"))))
                .andExpect(content().string(not(containsString("leaflet.js"))));
    }

    @Test
    void testResultsListCoachesByDistanceWithAMapOfPoints() throws Exception {
        when(backend.get("/coach/nearest?venueId=4&sportId=3&limit=8"))
                .thenReturn(
                        read(
                                "{\"venue\":{\"venueId\":4,\"venueName\":\"Arena Kemang\",\"latitude\":-6.2615,\"longitude\":106.8131},"
                                        + "\"nearest\":[{\"coach\":{\"coachId\":4,\"coachName\":\"Coach Bayu\"},\"distanceKm\":0.0,"
                                        + "\"trainingPackage\":{\"packageId\":6,\"packageName\":\"Minisoccer taktik\","
                                        + "\"venue\":{\"venueId\":4,\"venueName\":\"Arena Kemang\",\"latitude\":-6.2615,\"longitude\":106.8131}}},"
                                        + "{\"coach\":{\"coachId\":5,\"coachName\":\"Coach Rendy\"},\"distanceKm\":14.2,"
                                        + "\"trainingPackage\":{\"packageId\":7,\"packageName\":\"Kiper muda\","
                                        + "\"venue\":{\"venueId\":5,\"venueName\":\"Arena Cibubur\",\"latitude\":-6.35,\"longitude\":106.9}}}]}"));

        String page = mvc.perform(get("/coach-terdekat")
                        .param("venueId", "4")
                        .param("venueLabel", "Arena Kemang, Jakarta Selatan")
                        .param("sportId", "3"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("0 km")))
                .andExpect(content().string(containsString("di tempat ini")))
                .andExpect(content().string(containsString("14,2 km")))
                .andExpect(content().string(containsString("dari Arena Kemang")))
                .andExpect(content().string(containsString("leaflet.js")))
                .andExpect(content().string(containsString("/me/booking/baru?packageId=7")))
                .andReturn()
                .getResponse()
                .getContentAsString();

        org.junit.jupiter.api.Assertions.assertTrue(page.indexOf("Coach Bayu") < page.indexOf("Coach Rendy"));
        String points =
                page.replaceAll("(?s).*data-points=\"([^\"]*)\".*", "$1").replace("&quot;", "\"");
        JsonNode parsed = json.readTree(points);
        org.junit.jupiter.api.Assertions.assertEquals(3, parsed.size());
        org.junit.jupiter.api.Assertions.assertEquals(
                "origin", parsed.get(0).get("kind").asText());
        org.junit.jupiter.api.Assertions.assertEquals(
                2, parsed.get(2).get("rank").asInt());
        org.junit.jupiter.api.Assertions.assertEquals(
                -6.35, parsed.get(2).get("lat").asDouble());
    }

    @Test
    void testNoCoachesGivesAnExplanation() throws Exception {
        when(backend.get("/coach/nearest?venueId=4&limit=8"))
                .thenReturn(
                        read(
                                "{\"venue\":{\"venueId\":4,\"venueName\":\"Arena Kemang\",\"latitude\":-6.26,\"longitude\":106.8},\"nearest\":[]}"));

        mvc.perform(get("/coach-terdekat").param("venueId", "4"))
                .andExpect(content().string(containsString("Belum ada coach dengan paket aktif")));
    }

    @Test
    void testBackendRefusalIsShown() throws Exception {
        when(backend.get("/coach/nearest?venueId=2&limit=8"))
                .thenThrow(new BackendException(
                        400, "Arena Cibubur has no coordinate yet; fill latitude and longitude first"));

        mvc.perform(get("/coach-terdekat").param("venueId", "2"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("has no coordinate yet")));
    }
}
