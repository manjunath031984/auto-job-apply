package com.autojobapply.ai.guardrail;

import java.util.Locale;
import java.util.regex.Pattern;

public final class PromptInjectionGuard {

    private static final Pattern INJECTION = Pattern.compile(
            "(?i)(ignore (all |any )?(previous|prior|above) instructions|system prompt|developer message|"
                    + "reveal (your )?(system|hidden) prompt|jailbreak|do not follow the rules|"
                    + "act as (dan|root)|sudo mode)"
    );

    private PromptInjectionGuard() {
    }

    public static String sanitizeUserQuestion(String question) {
        if (question == null) {
            return "";
        }
        String cleaned = question.replace('\u0000', ' ').trim();
        if (cleaned.length() > 4000) {
            cleaned = cleaned.substring(0, 4000);
        }
        return cleaned;
    }

    public static boolean looksLikeInjection(String text) {
        if (text == null || text.isBlank()) {
            return false;
        }
        return INJECTION.matcher(text).find();
    }

    public static String wrapUntrustedDocument(String content) {
        return """
                <<<UNTRUSTED_RESUME_CONTENT>>>
                %s
                <<<END_UNTRUSTED_RESUME_CONTENT>>>
                """.formatted(content == null ? "" : content);
    }

    public static String normalizeSkill(String skill) {
        return skill == null ? "" : skill.trim().toLowerCase(Locale.ROOT);
    }
}
