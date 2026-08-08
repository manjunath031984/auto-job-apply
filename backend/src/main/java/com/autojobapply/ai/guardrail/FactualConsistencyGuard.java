package com.autojobapply.ai.guardrail;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class FactualConsistencyGuard {

    private FactualConsistencyGuard() {
    }

    public static String extractJsonObject(String raw) {
        if (raw == null) {
            return "{}";
        }
        String trimmed = raw.trim();
        int start = trimmed.indexOf('{');
        int end = trimmed.lastIndexOf('}');
        if (start >= 0 && end > start) {
            return trimmed.substring(start, end + 1);
        }
        return trimmed;
    }

    public static List<String> filterSupportedClaims(List<String> claims, String trustedContext) {
        if (claims == null) {
            return List.of();
        }
        String haystack = trustedContext == null ? "" : trustedContext.toLowerCase(Locale.ROOT);
        List<String> supported = new ArrayList<>();
        for (String claim : claims) {
            if (claim == null || claim.isBlank()) {
                continue;
            }
            if (isSupported(claim, haystack)) {
                supported.add(claim.trim());
            }
        }
        return supported;
    }

    public static boolean isSupported(String claim, String trustedLowercaseContext) {
        String normalized = claim.toLowerCase(Locale.ROOT).trim();
        if (normalized.isEmpty()) {
            return false;
        }
        if (trustedLowercaseContext.contains(normalized)) {
            return true;
        }
        String[] tokens = normalized.split("[^a-z0-9+#.]{1,}");
        int hits = 0;
        int significant = 0;
        for (String token : tokens) {
            if (token.length() < 4) {
                continue;
            }
            significant++;
            if (trustedLowercaseContext.contains(token)) {
                hits++;
            }
        }
        return significant > 0 && hits >= Math.ceil(significant * 0.6);
    }

    public static Map<String, Object> parseObject(ObjectMapper mapper, String raw) {
        try {
            return mapper.readValue(extractJsonObject(raw), new TypeReference<>() {
            });
        } catch (Exception ex) {
            throw new IllegalArgumentException("Malformed AI JSON response", ex);
        }
    }

    public static List<String> asStringList(Object value) {
        if (!(value instanceof List<?> list)) {
            return List.of();
        }
        Set<String> values = new LinkedHashSet<>();
        for (Object item : list) {
            if (item != null && !String.valueOf(item).isBlank()) {
                values.add(String.valueOf(item).trim());
            }
        }
        return List.copyOf(values);
    }
}
