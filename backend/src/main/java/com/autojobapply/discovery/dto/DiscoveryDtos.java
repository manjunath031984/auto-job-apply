package com.autojobapply.discovery.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class DiscoveryDtos {

    private DiscoveryDtos() {
    }

    public record StartDiscoveryRequest(
            UUID resumeId,
            @Size(max = 500) String query,
            @Min(1) @Max(50) Integer limit
    ) {
    }

    public record RankedJob(
            UUID jobId,
            String title,
            String company,
            String sourceUrl,
            double rankScore,
            String recommendation,
            List<String> matchedSkills,
            List<String> missingSkills
    ) {
    }

    public record DiscoveryRunResponse(
            UUID id,
            UUID userId,
            UUID resumeId,
            String status,
            String source,
            String query,
            int discoveredCount,
            int matchedCount,
            List<RankedJob> rankedJobs,
            String errorMessage,
            boolean autoSubmitDisabled,
            String reviewRequiredMessage,
            Map<String, Object> pipeline
    ) {
    }
}
