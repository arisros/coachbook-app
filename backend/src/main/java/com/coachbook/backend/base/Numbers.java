package com.coachbook.backend.base;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

// Human readable numbers built from the AUTO_INCREMENT id. Counting "the last number of the day + 1" lets two
// requests at the same moment pick the same number; the id is unique by construction.
public final class Numbers {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyyMMdd");

    private Numbers() {}

    // Stored briefly so the row can be inserted (the column is NOT NULL UNIQUE) before its id is known.
    // 12 characters, the width of the shortest number column (customer_number).
    public static String placeholder() {
        return "T" + UUID.randomUUID().toString().replace("-", "").substring(0, 11);
    }

    public static String dated(String prefix, LocalDate date, long id) {
        return String.format("%s-%s-%04d", prefix, date.format(DATE), id);
    }

    public static String plain(String prefix, long id) {
        return String.format("%s-%04d", prefix, id);
    }
}
