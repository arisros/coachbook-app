package com.coachbook.backend;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.coachbook.backend.auth.Roles;
import com.coachbook.backend.auth.TestTokens;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

// Real MySQL 8.4: Flyway migrations, the dev seed and Hibernate schema validation all run here.
@SpringBootTest(properties = "coachbook.jwt.secret=" + TestTokens.SECRET)
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@Testcontainers
class MasterDataIntegrationTest {

    @Container
    @ServiceConnection
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.4");

    @Autowired
    private MockMvc mvc;

    private static MockHttpServletRequestBuilder asAdmin(MockHttpServletRequestBuilder request) {
        return request.header(HttpHeaders.AUTHORIZATION, TestTokens.bearer(Roles.ADMIN));
    }

    @Test
    void testSeedIsLoaded() throws Exception {
        mvc.perform(asAdmin(get("/sport/getAll")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sport.length()").value(4))
                .andExpect(jsonPath("$.sport[0].themeColor").value("#19C3CF"));
        mvc.perform(asAdmin(get("/venue/getById/4")))
                .andExpect(jsonPath("$.venue[0].courtCount").value(3))
                .andExpect(jsonPath("$.venue[0].openTime").value("06:00"));
        mvc.perform(asAdmin(get("/coach/1/availability")))
                .andExpect(jsonPath("$.availability.length()").value(7))
                .andExpect(jsonPath("$.availability[0].startTime").value("06:00"))
                .andExpect(jsonPath("$.availability[0].endTime").value("11:00"));
    }

    @Test
    void testCustomerGetsNextNumber() throws Exception {
        mvc.perform(asAdmin(post("/customer/add"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customerName\":\"Bima Sakti\",\"email\":\"bima@example.com\"}"))
                .andExpect(status().isOk());
        mvc.perform(asAdmin(get("/customer/getAll")))
                .andExpect(jsonPath("$.customer[5].customerNumber").value("CUS-0006"))
                .andExpect(jsonPath("$.customer[5].email").value("bima@example.com"));
    }

    @Test
    void testVenueWithoutCoordinateAndDuplicateCoachEmail() throws Exception {
        mvc.perform(
                        asAdmin(post("/venue/add"))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        "{\"venueName\":\"Lapangan Baru\",\"address\":\"Jl. Baru\",\"city\":\"Depok\",\"phoneNumber\":\"0217000000\"}"))
                .andExpect(status().isOk());
        mvc.perform(
                        asAdmin(post("/coach/add"))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        "{\"coachName\":\"Coach Lain\",\"phoneNumber\":\"081200000000\",\"email\":\"MADE.SURF@example.com\",\"experienceYears\":1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status.responseMessage")
                        .value("Coach with email made.surf@example.com already exists"));
    }

    @Test
    void testDeletingCoachRemovesItsAvailability() throws Exception {
        mvc.perform(
                        asAdmin(post("/coach/add"))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        "{\"coachName\":\"Coach Sementara\",\"phoneNumber\":\"081299999999\",\"email\":\"temp@example.com\",\"experienceYears\":2}"))
                .andExpect(status().isOk());
        mvc.perform(asAdmin(put("/coach/8/availability"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[{\"dayOfWeek\":2,\"startTime\":\"08:00\",\"endTime\":\"10:00\"}]"))
                .andExpect(status().isOk());
        mvc.perform(asAdmin(delete("/coach/deleteById/8"))).andExpect(status().isOk());
        mvc.perform(asAdmin(get("/coach/8/availability")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status.responseMessage").value("Coach with id 8 not found"));
    }

    @Test
    void testHealthNeedsNoKeyButApiDoes() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
        mvc.perform(get("/coach/getAll")).andExpect(status().isUnauthorized());
    }
}
