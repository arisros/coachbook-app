package com.coachbook.frontend.master;

import java.util.Map;

// The small coloured sticker that names a sport in a table row.
public record SportTag(String icon, String label) {

    private static final Map<String, String> LABELS =
            Map.of("surf", "Surf", "skate", "Skate", "soccer", "Soccer", "swim", "Swim");

    public static SportTag of(String icon) {
        return new SportTag(icon, LABELS.getOrDefault(icon, icon));
    }
}
