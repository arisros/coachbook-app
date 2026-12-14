package com.coachbook.backend.master.sport;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.coachbook.backend.auth.AuthErrorHandler;
import com.coachbook.backend.auth.Roles;
import com.coachbook.backend.auth.SecurityConfig;
import com.coachbook.backend.auth.TestTokens;
import com.coachbook.backend.base.ServiceException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(SportController.class)
@Import({SecurityConfig.class, AuthErrorHandler.class})
@TestPropertySource(properties = "coachbook.jwt.secret=" + TestTokens.SECRET)
class SportControllerTest {

    private static final String ADMIN = TestTokens.bearer(Roles.ADMIN);

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private SportService sportService;

    @Test
    void testGetAllWrapsListWithStatus() throws Exception {
        Sport surfing = new Sport();
        surfing.setSportId(1L);
        surfing.setSportName("Surfing");
        when(sportService.getAllSport()).thenReturn(List.of(surfing));

        mvc.perform(get("/sport/getAll").header(HttpHeaders.AUTHORIZATION, ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status.responseCode").value(200))
                .andExpect(jsonPath("$.status.responseMessage").value("Success"))
                .andExpect(jsonPath("$.sport[0].sportName").value("Surfing"));
    }

    @Test
    void testAddReturnsBareStatus() throws Exception {
        mvc.perform(
                        post("/sport/add")
                                .header(HttpHeaders.AUTHORIZATION, ADMIN)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        "{\"sportName\":\"Surfing\",\"category\":\"OUTDOOR\",\"minPlayers\":1,\"maxPlayers\":2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.responseCode").value(200))
                .andExpect(jsonPath("$.responseMessage").value("Success"));
    }

    @Test
    void testServiceErrorBecomes400() throws Exception {
        doThrow(new ServiceException("Sport Surfing already exists"))
                .when(sportService)
                .saveSport(any());

        mvc.perform(post("/sport/add")
                        .header(HttpHeaders.AUTHORIZATION, ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sportName\":\"Surfing\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status.responseCode").value(400))
                .andExpect(jsonPath("$.status.responseMessage").value("Sport Surfing already exists"));
    }

    @Test
    void testNotFoundBecomes400() throws Exception {
        when(sportService.getSportById(99L)).thenThrow(new ServiceException("Sport with id 99 not found"));

        mvc.perform(get("/sport/getById/99").header(HttpHeaders.AUTHORIZATION, ADMIN))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status.responseMessage").value("Sport with id 99 not found"));
    }

    @Test
    void testBrokenJsonBecomes400() throws Exception {
        mvc.perform(post("/sport/add")
                        .header(HttpHeaders.AUTHORIZATION, ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"minPlayers\": \"many\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(
                        jsonPath("$.status.responseMessage").value("Request body or parameter has the wrong format"));
    }

    @Test
    void testUnexpectedErrorBecomes500WithGenericMessage() throws Exception {
        when(sportService.getAllSport()).thenThrow(new IllegalStateException("connection refused"));

        mvc.perform(get("/sport/getAll").header(HttpHeaders.AUTHORIZATION, ADMIN))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status.responseMessage")
                        .value("We are having server's problem. Sorry for this inconvenience"));
    }
}
