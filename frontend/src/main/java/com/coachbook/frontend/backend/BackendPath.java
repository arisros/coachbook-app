package com.coachbook.frontend.backend;

import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.web.util.UriComponentsBuilder;

// Builds a backend path with query parameters, encoding every value so "&", "%" and spaces stay inside their value.
// BackendClient sends such a path as it is, without encoding it a second time.
public final class BackendPath {

    private BackendPath() {}

    // of("/booking/getAll", "date", "2027-01-09", "status", null) -> "/booking/getAll?date=2027-01-09"
    public static String of(String path, Object... nameValuePairs) {
        UriComponentsBuilder builder = UriComponentsBuilder.fromPath(path);
        Map<String, Object> values = new LinkedHashMap<>();
        for (int i = 0; i + 1 < nameValuePairs.length; i += 2) {
            Object value = nameValuePairs[i + 1];
            if (value == null || value.toString().isBlank()) {
                continue;
            }
            String name = nameValuePairs[i].toString();
            builder.queryParam(name, "{" + name + "}");
            values.put(name, value.toString().trim());
        }
        return builder.encode().buildAndExpand(values).toUriString();
    }
}
