package com.autojobapply.resume.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public final class ResumeDtos {

    private ResumeDtos() {
    }

    public record CreateResumeRequest(
            @NotBlank @Size(max = 200) String title,
            @Size(max = 1000) String storagePath,
            @Size(max = 500) String originalFilename,
            @Size(max = 200) String contentType,
            @Min(0) Long fileSizeBytes,
            Boolean primary
    ) {
    }

    public record UpdateResumeRequest(
            @Size(max = 200) String title,
            @Size(max = 32) String status,
            Boolean primary
    ) {
    }

    public record ResumeResponse(
            UUID id,
            UUID userId,
            String title,
            String storagePath,
            String originalFilename,
            String contentType,
            Long fileSizeBytes,
            String status,
            boolean primary,
            String failureReason,
            Instant processingStartedAt,
            Instant processingCompletedAt
    ) {
    }

    public record CreateResumeVersionRequest(
            @NotBlank String contentText,
            Map<String, Object> parsedJson,
            @Size(max = 1000) String storagePath
    ) {
    }

    public record ResumeVersionResponse(
            UUID id,
            UUID resumeId,
            UUID userId,
            int versionNumber,
            String contentText,
            Map<String, Object> parsedJson,
            String storagePath
    ) {
    }

    public record CreateResumeChunkRequest(
            @NotNull @Min(0) Integer chunkIndex,
            @NotBlank String content,
            Map<String, Object> metadata
    ) {
    }

    public record ResumeChunkResponse(
            UUID id,
            UUID resumeVersionId,
            UUID userId,
            int chunkIndex,
            String content,
            Map<String, Object> metadata
    ) {
    }

    public record ResumeSectionResponse(
            UUID id,
            UUID resumeVersionId,
            UUID userId,
            String sectionType,
            String title,
            String content,
            int sortOrder
    ) {
    }
}
