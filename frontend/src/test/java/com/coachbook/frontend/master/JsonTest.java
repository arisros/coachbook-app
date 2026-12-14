package com.coachbook.frontend.master;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;

class JsonTest {

    // Built like Spring Boot builds its mapper, which ignores fields the backend adds later.
    private final ObjectMapper json = Jackson2ObjectMapperBuilder.json().build();

    @Test
    void testBodyDropsTheIdBlanksAndNulls() {
        Venue form = new Venue(7L, "  Arena  ", "Jl. 1", "Bogor", null, null, "", "0211234567", 2, "07:00", " ");

        Map<String, Object> body = Json.body(json, form, "venueId");

        assertEquals("Arena", body.get("venueName"));
        assertEquals(2, body.get("courtCount"));
        assertFalse(body.containsKey("venueId"));
        assertFalse(body.containsKey("latitude"));
        assertFalse(body.containsKey("gmapsUrl"));
        assertFalse(body.containsKey("closeTime"));
    }

    @Test
    void testBodyKeepsAFalseCheckbox() {
        Sport form = new Sport(null, "Panahan", "OUTDOOR", null, 1, 4, false, "#FFD23F", "skate");

        assertEquals(false, Json.body(json, form, "sportId").get("active"));
    }

    @Test
    void testListAndFirstReadBackendRows() throws Exception {
        var answer = json.readTree("{\"sport\":[{\"sportId\":1,\"sportName\":\"Surfing\",\"active\":true,"
                + "\"unknownField\":1},{\"sportId\":2,\"sportName\":\"Skate\"}]}");

        List<Sport> sports = Json.list(json, answer, "sport", Sport.class);

        assertEquals(2, sports.size());
        assertEquals("Surfing", Json.first(json, answer, "sport", Sport.class).sportName());
        assertFalse(sports.get(1).active());
        assertEquals(null, Json.first(json, answer, "missing", Sport.class));
    }

    @Test
    void testSearchIgnoresCaseAndEmptyQuery() {
        assertTrue(Json.matches(null, "x"));
        assertTrue(Json.matches("  ", "x"));
        assertTrue(Json.matches("kem", "Arena Kemang", null));
        assertFalse(Json.matches("zzz", "Arena Kemang"));
    }
}
