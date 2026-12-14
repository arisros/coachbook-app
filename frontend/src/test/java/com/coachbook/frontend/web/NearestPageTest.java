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
        when(backend.get("/package/getAll?activeOnly=true"))
                .thenReturn(
                        read(
                                "{\"trainingPackage\":["
                                        + activePackage(6, 4, "Coach Bayu", true, 3)
                                        + "," + activePackage(7, 4, "Coach Bayu", true, 3)
                                        + "," + activePackage(8, 5, "Coach Off", false, 3)
                                        + "," + activePackage(9, 6, "Coach Made", true, 1)
                                        + ",{\"packageId\":10,\"coach\":{\"coachId\":7,\"coachName\":\"Coach Jauh\",\"active\":true},"
                                        + "\"sport\":{\"sportId\":3,\"active\":true},\"venue\":{\"venueName\":\"Tanpa Koordinat\"}}]}"));
    }

    private static String activePackage(int packageId, int coachId, String coachName, boolean isActive, int sportId) {
        return "{\"packageId\":" + packageId + ",\"packageName\":\"Paket " + packageId + "\",\"coach\":{\"coachId\":"
                + coachId + ",\"coachName\":\"" + coachName + "\",\"active\":" + isActive + "},\"sport\":{\"sportId\":"
                + sportId + ",\"active\":true},\"venue\":{\"venueId\":4,\"venueName\":\"Arena Kemang\","
                + "\"latitude\":-6.2615,\"longitude\":106.8131}}";
    }

    @Test
    void testPageIsOpenToVisitorsAndOnlyOffersVenuesWithACoordinate() throws Exception {
        mvc.perform(get("/coach-terdekat"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-has-origin=\"false\"")))
                .andExpect(content().string(containsString("value=\"Arena Kemang, Jakarta Selatan\"")))
                .andExpect(content().string(not(containsString("Arena Cibubur"))))
                .andExpect(content().string(containsString("Minisoccer")))
                .andExpect(content().string(not(containsString("Lama"))));
    }

    @Test
    void testWithoutALocationTheAvailableCoachesAreListedOnceWithoutADistance() throws Exception {
        String page = mvc.perform(get("/coach-terdekat").param("sportId", ""))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Coach Made")))
                .andExpect(content().string(not(containsString("Coach Off"))))
                .andExpect(content().string(not(containsString("Coach Jauh"))))
                .andExpect(content().string(not(containsString("class=\"km\""))))
                .andExpect(content().string(not(containsString("&quot;origin&quot;"))))
                .andReturn()
                .getResponse()
                .getContentAsString();

        org.junit.jupiter.api.Assertions.assertEquals(2, page.split("<h3>Coach Bayu</h3>", -1).length);

        mvc.perform(get("/coach-terdekat").param("sportId", "3"))
                .andExpect(content().string(containsString("Coach Bayu")))
                .andExpect(content().string(not(containsString("Coach Made"))));
    }

    @Test
    void testVisitorLocationSortsCoachesOnThePageAndInTheHomeFragment() throws Exception {
        when(backend.get("/coach/nearest?latitude=-6.262&longitude=106.813&limit=8"))
                .thenReturn(
                        read(
                                "{\"venue\":null,\"nearest\":[{\"coach\":{\"coachId\":5,\"coachName\":\"Coach Rendy\"},\"distanceKm\":3.4,"
                                        + "\"trainingPackage\":{\"packageId\":7,\"packageName\":\"Kiper muda\","
                                        + "\"venue\":{\"venueId\":5,\"venueName\":\"Arena Kuningan\",\"latitude\":-6.23,\"longitude\":106.83}}}]}"));

        mvc.perform(get("/coach-terdekat").param("latitude", "-6.262").param("longitude", "106.813"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-has-origin=\"true\"")))
                .andExpect(content().string(containsString("3,4 km")))
                .andExpect(content().string(containsString("dari lokasi kamu")));

        mvc.perform(get("/coach-terdekat/sekitar").param("latitude", "-6.262").param("longitude", "106.813"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Coach Rendy")))
                .andExpect(content().string(containsString("3,4 km")))
                .andExpect(content().string(not(containsString("<html"))));
    }

    @Test
    void testHomeListsAvailableCoachesAndAsksForTheLocation() throws Exception {
        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Coach Bayu")))
                .andExpect(content().string(containsString("data-url=\"/coach-terdekat/sekitar\"")))
                .andExpect(content().string(containsString("visitor-location.js")))
                .andExpect(content().string(containsString("favicon.svg")));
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
