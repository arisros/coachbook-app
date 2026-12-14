package com.coachbook.backend.master.venue;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class GmapsUrlParser {

    private static final String NUMBER = "(-?\\d{1,3}(?:\\.\\d+)?)";

    // !3d!4d is the pinned place; @lat,lng is only the map centre, so it is tried after it.
    private static final List<Pattern> PATTERNS = List.of(
            Pattern.compile("!3d" + NUMBER + "!4d" + NUMBER),
            Pattern.compile("@" + NUMBER + "," + NUMBER),
            Pattern.compile("[?&](?:q|query|ll|destination)=" + NUMBER + ",\\s*" + NUMBER));

    private GmapsUrlParser() {}

    public static boolean isShortLink(String url) {
        String lower = url.toLowerCase();
        return lower.contains("maps.app.goo.gl") || lower.contains("goo.gl/maps");
    }

    public static Optional<Coordinate> parse(String url) {
        if (url == null || url.isBlank()) {
            return Optional.empty();
        }
        String decoded = URLDecoder.decode(url.trim(), StandardCharsets.UTF_8);
        for (Pattern pattern : PATTERNS) {
            Matcher matcher = pattern.matcher(decoded);
            if (matcher.find()) {
                return Optional.of(
                        new Coordinate(Double.parseDouble(matcher.group(1)), Double.parseDouble(matcher.group(2))));
            }
        }
        return Optional.empty();
    }
}
