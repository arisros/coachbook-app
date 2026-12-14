package com.coachbook.backend.master.coach;

import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.coachbook.backend.auth.AuthErrorHandler;
import com.coachbook.backend.auth.Roles;
import com.coachbook.backend.auth.SecurityConfig;
import com.coachbook.backend.auth.TestTokens;
import com.coachbook.backend.base.ServiceException;
import java.time.LocalTime;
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

@WebMvcTest(CoachController.class)
@Import({SecurityConfig.class, AuthErrorHandler.class})
@TestPropertySource(properties = "coachbook.jwt.secret=" + TestTokens.SECRET)
class CoachControllerTest {

    private static final String ADMIN = TestTokens.bearer(Roles.ADMIN);

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private CoachService coachService;

    @Test
    void testGetAvailabilityUsesHourMinuteTimes() throws Exception {
        Coach coach = new Coach();
        coach.setCoachId(1L);
        CoachAvailability monday = new CoachAvailability(1, LocalTime.of(6, 0), LocalTime.of(11, 0));
        monday.setCoach(coach);
        when(coachService.getAvailability(1L)).thenReturn(List.of(monday));

        mvc.perform(get("/coach/1/availability").header(HttpHeaders.AUTHORIZATION, ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availability[0].coachId").value(1))
                .andExpect(jsonPath("$.availability[0].dayOfWeek").value(1))
                .andExpect(jsonPath("$.availability[0].startTime").value("06:00"))
                .andExpect(jsonPath("$.availability[0].endTime").value("11:00"))
                .andExpect(jsonPath("$.availability[0].coach").doesNotExist());
    }

    @Test
    void testReplaceAvailability() throws Exception {
        mvc.perform(put("/coach/1/availability")
                        .header(HttpHeaders.AUTHORIZATION, ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[{\"dayOfWeek\":1,\"startTime\":\"06:00\",\"endTime\":\"11:00\"}]"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.responseMessage").value("Success"));
        verify(coachService).replaceAvailability(eq(1L), anyList());
    }

    @Test
    void testReplaceAvailabilityOverlapIs400() throws Exception {
        doThrow(new ServiceException("10:00-12:00 overlaps 06:00-11:00 on Wednesday"))
                .when(coachService)
                .replaceAvailability(eq(1L), anyList());

        mvc.perform(put("/coach/1/availability")
                        .header(HttpHeaders.AUTHORIZATION, ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[]"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status.responseMessage").value("10:00-12:00 overlaps 06:00-11:00 on Wednesday"));
    }

    @Test
    void testDeleteCoach() throws Exception {
        mvc.perform(delete("/coach/deleteById/3").header(HttpHeaders.AUTHORIZATION, ADMIN))
                .andExpect(status().isOk());
        verify(coachService).deleteCoachById(3L);
    }
}
