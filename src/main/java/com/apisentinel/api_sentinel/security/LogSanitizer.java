package com.apisentinel.api_sentinel.security;

public final class LogSanitizer {

    private LogSanitizer() {
    }

    public static String sanitize(String input) {
        if (input == null) {
            return "";
        }
        String cleaned = input.replaceAll("[\\r\\n\\t\\p{Cntrl}]", " ").trim();
        return cleaned.length() <= 500 ? cleaned : cleaned.substring(0, 500);
    }

    public static String sanitize(String input, int maxLen) {
        if (input == null) {
            return "";
        }
        String cleaned = input.replaceAll("[\\r\\n\\t\\p{Cntrl}]", " ").trim();
        return cleaned.length() <= maxLen ? cleaned : cleaned.substring(0, maxLen);
    }
}
