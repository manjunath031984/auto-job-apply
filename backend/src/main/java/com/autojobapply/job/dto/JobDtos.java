package com.autojobapply.job.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class JobDtos {

    private JobDtos() {
    }

    public record CreateJobRequest(
            @NotBlank @Size(max = 500) String title,
            @Size(max = 300) String company,
            @Size(max = 300) String location,
            String description,
            List<@Size(max = 100) String> skills,
            @Min(0) Integer experienceYears,
            @Size(max = 300) String experience,
            BigDecimal salaryMin,
            BigDecimal salaryMax,
            @Size(max = 8) String salaryCurrency,
            @Size(max = 64) String employmentType,
            @Size(max = 100) String source,
            @Size(max = 1000) String sourceUrl,
            Instant postedDate,
            Map<String, Object> rawPayload
    ) {
    }

    public record UpdateJobRequest(
            @Size(max = 500) String title,
            @Size(max = 300) String company,
            @Size(max = 300) String location,
            String description,
            List<@Size(max = 100) String> skills,
            @Min(0) Integer experienceYears,
            @Size(max = 300) String experience,
            BigDecimal salaryMin,
            BigDecimal salaryMax,
            @Size(max = 8) String salaryCurrency,
            @Size(max = 64) String employmentType,
            @Size(max = 100) String source,
            @Size(max = 1000) String sourceUrl,
            Instant postedDate,
            Map<String, Object> rawPayload
    ) {
    }

    public record JobResponse(
            UUID id,
            String externalId,
            String source,
            String title,
            String company,
            String location,
            String description,
            List<String> skills,
            Integer experienceYears,
            String experience,
            BigDecimal salaryMin,
            BigDecimal salaryMax,
            String salaryCurrency,
            String employmentType,
            String sourceUrl,
            Instant postedDate,
            UUID createdByUserId
    ) {
    }

    public record JobPageResponse(
            List<JobResponse> content,
            int page,
            int size,
            long totalElements,
            int totalPages
    ) {
    }
}
