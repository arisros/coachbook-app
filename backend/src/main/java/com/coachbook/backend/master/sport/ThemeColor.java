package com.coachbook.backend.master.sport;

import java.util.regex.Pattern;

final class ThemeColor {

    static final String INK = "#1E1E24";
    static final double MIN_CONTRAST = 4.5;

    private static final Pattern HEX = Pattern.compile("^#[0-9A-Fa-f]{6}$");

    private ThemeColor() {}

    static boolean isHex(String value) {
        return value != null && HEX.matcher(value).matches();
    }

    // WCAG 2.1 contrast ratio; ink text sits on the theme colour, see site/brand/guide.html
    static double contrastWithInk(String hex) {
        double a = luminance(hex);
        double b = luminance(INK);
        return (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05);
    }

    private static double luminance(String hex) {
        int rgb = Integer.parseInt(hex.substring(1), 16);
        return 0.2126 * channel((rgb >> 16) & 0xFF)
                + 0.7152 * channel((rgb >> 8) & 0xFF)
                + 0.0722 * channel(rgb & 0xFF);
    }

    private static double channel(int value) {
        double c = value / 255.0;
        return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }
}
