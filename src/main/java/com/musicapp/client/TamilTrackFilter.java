package com.musicapp.client;

import org.springframework.util.StringUtils;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Utility for scoping catalog queries and filtering results to Tamil-language tracks.
 */
public final class TamilTrackFilter {

    private static final Pattern TAMIL_UNICODE_PATTERN = Pattern.compile("[\\u0B80-\\u0BFF]");
    private static final Pattern TAMIL_KEYWORD_PATTERN = Pattern.compile(
            "(?:^|[^a-z0-9])(tamil|tamizh|thamizh|kollywood|chennai|madras|carnatic|gaana|kuthu|"
                    + "ilayaraja|ilaiyaraaja|anirudh|ar\\s*rahman|yuvan|harris\\s*jayaraj|"
                    + "sid\\s*sriram|dhanush|hiphop\\s*tamizha|margib)(?:[^a-z0-9]|$)",
            Pattern.CASE_INSENSITIVE
    );

    private TamilTrackFilter() {
    }

    public static boolean isTamilTrack(String... fields) {
        if (fields == null) {
            return false;
        }
        for (String field : fields) {
            if (!StringUtils.hasText(field)) {
                continue;
            }
            if (TAMIL_UNICODE_PATTERN.matcher(field).find()
                    || TAMIL_KEYWORD_PATTERN.matcher(field.toLowerCase(Locale.ROOT)).find()) {
                return true;
            }
        }
        return false;
    }

    public static String buildTamilSearchQuery(String rawQuery) {
        if (!StringUtils.hasText(rawQuery)) {
            return "tamil";
        }
        String trimmed = rawQuery.trim();
        if (isTamilTrack(trimmed)) {
            return trimmed;
        }
        return "tamil " + trimmed;
    }
}
