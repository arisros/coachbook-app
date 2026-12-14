package com.coachbook.frontend.master;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// A coach's week as seven lines of text, "06:00-11:00, 15:00-18:00", one line per day Monday to Sunday.
public final class WeeklyHours {

    public static final List<String> DAYS = List.of("Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu", "Minggu");

    private static final Pattern RANGE = Pattern.compile("^(\\d{1,2}):(\\d{2})\\s*-\\s*(\\d{1,2}):(\\d{2})$");

    private WeeklyHours() {}

    public static List<String> empty() {
        return new ArrayList<>(List.of("", "", "", "", "", "", ""));
    }

    // From the backend rows to the seven text boxes.
    public static List<String> toText(JsonNode rows) {
        List<String> lines = empty();
        for (JsonNode row : rows) {
            int index = row.path("dayOfWeek").asInt() - 1;
            if (index < 0 || index > 6) {
                continue;
            }
            String range =
                    row.path("startTime").asText() + "-" + row.path("endTime").asText();
            lines.set(index, lines.get(index).isEmpty() ? range : lines.get(index) + ", " + range);
        }
        return lines;
    }

    // From the seven text boxes to the rows the backend wants. A bad line names its day.
    public static List<Map<String, Object>> toRows(List<String> lines) {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (int day = 0; day < Math.min(7, lines == null ? 0 : lines.size()); day++) {
            String line = lines.get(day) == null ? "" : lines.get(day).trim();
            if (line.isEmpty()) {
                continue;
            }
            for (String part : line.split(",")) {
                Matcher range = RANGE.matcher(part.trim());
                if (!range.matches()) {
                    throw new IllegalArgumentException(DAYS.get(day) + ": \"" + part.trim()
                            + "\" bukan jam yang benar, tulis seperti 06:00-11:00");
                }
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("dayOfWeek", day + 1);
                row.put("startTime", time(range.group(1), range.group(2)));
                row.put("endTime", time(range.group(3), range.group(4)));
                rows.add(row);
            }
        }
        return rows;
    }

    public static List<String> workDays(JsonNode rows) {
        boolean[] worked = new boolean[7];
        for (JsonNode row : rows) {
            int index = row.path("dayOfWeek").asInt() - 1;
            if (index >= 0 && index <= 6) {
                worked[index] = true;
            }
        }
        List<String> days = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            if (worked[i]) {
                days.add(DAYS.get(i).substring(0, 3));
            }
        }
        return days;
    }

    private static String time(String hour, String minute) {
        int h = Integer.parseInt(hour);
        int m = Integer.parseInt(minute);
        if (h > 23 || m > 59) {
            throw new IllegalArgumentException("Jam " + hour + ":" + minute + " tidak ada, pakai 00:00 sampai 23:59");
        }
        return String.format("%02d:%02d", h, m);
    }
}
