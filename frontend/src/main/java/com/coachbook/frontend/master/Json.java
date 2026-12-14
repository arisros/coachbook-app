package com.coachbook.frontend.master;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Small conversions between backend JSON, records and request bodies.
public final class Json {

    private Json() {}

    public static <T> List<T> list(ObjectMapper mapper, JsonNode answer, String key, Class<T> type) {
        JsonNode rows = answer.path(key);
        if (!rows.isArray()) {
            return List.of();
        }
        return mapper.convertValue(rows, mapper.getTypeFactory().constructCollectionType(List.class, type));
    }

    public static <T> T first(ObjectMapper mapper, JsonNode answer, String key, Class<T> type) {
        List<T> rows = list(mapper, answer, key, type);
        return rows.isEmpty() ? null : rows.get(0);
    }

    // The request body for the backend: the id (the URL carries it), blank text and empty numbers are left out.
    public static Map<String, Object> body(ObjectMapper mapper, Object form, String idField) {
        Map<String, Object> raw = mapper.convertValue(form, new TypeReference<LinkedHashMap<String, Object>>() {});
        Map<String, Object> body = new LinkedHashMap<>();
        raw.forEach((name, value) -> {
            boolean blank = value == null || (value instanceof String text && text.isBlank());
            if (!blank && !name.equals(idField)) {
                body.put(name, value instanceof String text ? text.trim() : value);
            }
        });
        return body;
    }

    public static boolean matches(String q, String... fields) {
        if (q == null || q.isBlank()) {
            return true;
        }
        String needle = q.trim().toLowerCase();
        for (String field : fields) {
            if (field != null && field.toLowerCase().contains(needle)) {
                return true;
            }
        }
        return false;
    }
}
