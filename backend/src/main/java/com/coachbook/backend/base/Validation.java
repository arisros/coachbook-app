package com.coachbook.backend.base;

import java.util.Locale;
import java.util.regex.Pattern;

public final class Validation {

    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final Pattern PHONE = Pattern.compile("^\\+?\\d{8,15}$");

    private Validation() {}

    public static void requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new ServiceException("Field " + field + " is required");
        }
    }

    public static String count(long n, String noun) {
        return n + " " + noun + (n == 1 ? "" : "s");
    }

    public static String normalizeEmail(String value) {
        return value == null ? null : value.trim().toLowerCase(Locale.ROOT);
    }

    public static void requireEmail(String value, String field) {
        requireText(value, field);
        if (!EMAIL.matcher(value).matches()) {
            throw new ServiceException("Field " + field + " is not a valid email address");
        }
    }

    public static void optionalPhone(String value, String field) {
        if (value != null && !value.isBlank() && !PHONE.matcher(value).matches()) {
            throw new ServiceException("Field " + field + " must be 8 to 15 digits");
        }
    }

    public static void requirePhone(String value, String field) {
        requireText(value, field);
        optionalPhone(value, field);
    }
}
