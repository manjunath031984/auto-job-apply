package com.autojobapply.matching.scoring;

import com.autojobapply.ai.guardrail.PromptInjectionGuard;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class DeterministicMatchScorer {

    private static final Pattern YEARS = Pattern.compile("(\\d+)\\s*\\+?\\s*(years?|yrs?)");

    private DeterministicMatchScorer() {
    }

    public static MatchBreakdown score(
            List<String> requiredSkills,
            List<String> resumeSkills,
            String resumeText,
            Integer jobExperienceYears,
            double semanticScore
    ) {
        List<String> required = normalizeList(requiredSkills);
        Set<String> candidateSkills = new LinkedHashSet<>(normalizeList(resumeSkills));
        String haystack = resumeText == null ? "" : resumeText.toLowerCase(Locale.ROOT);

        List<String> matched = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        for (String skill : required) {
            if (candidateSkills.contains(skill) || haystack.contains(skill)) {
                matched.add(skill);
            } else {
                missing.add(skill);
            }
        }

        double skillScore = required.isEmpty()
                ? (matched.isEmpty() ? 0.5 : 1.0)
                : (double) matched.size() / (double) required.size();

        Integer candidateYears = extractYears(resumeText);
        double experienceScore;
        if (jobExperienceYears == null) {
            experienceScore = 0.7;
        } else if (candidateYears == null) {
            experienceScore = 0.4;
        } else if (candidateYears >= jobExperienceYears) {
            experienceScore = 1.0;
        } else if (candidateYears >= Math.max(0, jobExperienceYears - 1)) {
            experienceScore = 0.7;
        } else {
            experienceScore = Math.max(0.0, candidateYears / (double) Math.max(jobExperienceYears, 1));
        }

        double semantic = clamp(semanticScore);
        double overall = clamp(0.50 * skillScore + 0.20 * experienceScore + 0.30 * semantic);
        String recommendation = recommendationFor(overall);

        List<String> strengths = new ArrayList<>();
        if (!matched.isEmpty()) {
            strengths.add("Matched skills: " + String.join(", ", matched));
        }
        if (experienceScore >= 0.7) {
            strengths.add("Experience aligns with role expectations");
        }
        if (semantic >= 0.6) {
            strengths.add("Strong semantic overlap with job description");
        }

        List<String> gaps = new ArrayList<>();
        if (!missing.isEmpty()) {
            gaps.add("Missing skills: " + String.join(", ", missing));
        }
        if (experienceScore < 0.7) {
            gaps.add("Experience may be below requested level");
        }
        if (semantic < 0.4) {
            gaps.add("Limited semantic overlap with job description");
        }

        return new MatchBreakdown(
                round(overall),
                round(skillScore),
                round(experienceScore),
                round(semantic),
                matched,
                missing,
                strengths,
                gaps,
                recommendation,
                candidateYears
        );
    }

    public static String recommendationFor(double overall) {
        if (overall >= 0.85) {
            return "STRONG_MATCH";
        }
        if (overall >= 0.70) {
            return "GOOD_MATCH";
        }
        if (overall >= 0.45) {
            return "PARTIAL_MATCH";
        }
        return "POOR_MATCH";
    }

    public static Integer extractYears(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        Matcher matcher = YEARS.matcher(text.toLowerCase(Locale.ROOT));
        int max = -1;
        while (matcher.find()) {
            max = Math.max(max, Integer.parseInt(matcher.group(1)));
        }
        return max < 0 ? null : max;
    }

    private static List<String> normalizeList(List<String> values) {
        if (values == null) {
            return List.of();
        }
        LinkedHashSet<String> normalized = new LinkedHashSet<>();
        for (String value : values) {
            String skill = PromptInjectionGuard.normalizeSkill(value);
            if (!skill.isBlank()) {
                normalized.add(skill);
            }
        }
        return List.copyOf(normalized);
    }

    private static double clamp(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return 0.0;
        }
        return Math.max(0.0, Math.min(1.0, value));
    }

    private static BigDecimal round(double value) {
        return BigDecimal.valueOf(value).setScale(4, RoundingMode.HALF_UP);
    }

    public record MatchBreakdown(
            BigDecimal overallScore,
            BigDecimal skillScore,
            BigDecimal experienceMatch,
            BigDecimal semanticScore,
            List<String> matchedSkills,
            List<String> missingSkills,
            List<String> strengths,
            List<String> gaps,
            String recommendation,
            Integer inferredCandidateYears
    ) {
    }
}
