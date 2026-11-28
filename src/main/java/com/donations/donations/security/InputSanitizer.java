package com.donations.donations.security;

import java.util.regex.Pattern;

/**
 * Sanitizador de inputs contra XSS, HTML Injection e URLs maliciosos (Item 14 e Item 15).
 */
public final class InputSanitizer {

    private static final Pattern SCRIPT_TAGS = Pattern.compile("(?i)<\\s*/?\\s*(script|iframe|object|embed|svg|meta|link|style|form)[^>]*>");
    private static final Pattern EVENT_HANDLERS = Pattern.compile("(?i)\\bon[a-z]+\\s*=");
    private static final Pattern HTML_TAGS = Pattern.compile("<[^>]+>");

    private InputSanitizer() {
    }

    public static String sanitizeText(String input, int maxLength) {
        if (input == null) return null;
        String cleaned = input.replace("\0", "").trim();
        cleaned = SCRIPT_TAGS.matcher(cleaned).replaceAll("");
        cleaned = EVENT_HANDLERS.matcher(cleaned).replaceAll("");
        cleaned = HTML_TAGS.matcher(cleaned).replaceAll("");
        cleaned = cleaned.replace("javascript:", "").replace("vbscript:", "");
        if (maxLength > 0 && cleaned.length() > maxLength) {
            cleaned = cleaned.substring(0, maxLength);
        }
        return cleaned;
    }

    public static String sanitizeUrl(String url) {
        if (url == null) return null;
        String trimmed = url.replace("\0", "").trim();
        if (trimmed.isEmpty()) return "";
        String lower = trimmed.toLowerCase();
        if (lower.startsWith("javascript:") || lower.startsWith("data:") || lower.startsWith("vbscript:")) {
            throw new IllegalArgumentException("URL inválido ou inseguro detetado.");
        }
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
            trimmed = "https://" + trimmed;
        }
        if (trimmed.length() > 512) {
            throw new IllegalArgumentException("O URL excede o comprimento máximo permitido.");
        }
        return trimmed;
    }

    public static String maskPhone(String phone) {
        if (phone == null || phone.isBlank()) return null;
        String digits = phone.replaceAll("\\D", "");
        if (digits.length() < 6) return "***";
        return digits.substring(0, 2) + "*****" + digits.substring(digits.length() - 2);
    }
}
