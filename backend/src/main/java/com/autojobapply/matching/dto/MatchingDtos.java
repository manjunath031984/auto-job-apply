package com.autojobapply.matching.dto;

import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public final class MatchingDtos {

    private MatchingDtos() {
    }

    public record MatchJobRequest(
            @NotNull UUID jobId,
            @NotNull UUID resumeId
    ) {
    }

    public record MatchResponse(
            UUID id,
            UUID userId,
            UUID jobId,
            UUID resumeId,
            BigDecimal overallScore,
            BigDecimal skillScore,
            BigDecimal experienceMatch,
            BigDecimal semanticScore,
            List<String> matchedSkills,
            List<String> missingSkills,
            List<String> strengths,
            List<String> gaps,
            String recommendation,
            String rationale,
            List<String> extractedRequiredSkills
    ) {
    }
}
