package com.autojobapply.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class ApplicationDtos {

    private ApplicationDtos() {
    }

    public record CreateApplicationRequest(
            @NotNull UUID jobId,
            UUID resumeId,
            UUID resumeVersionId,
            UUID coverLetterId,
            UUID generatedResumeId,
            @Size(max = 5000) String notes,
            @Size(max = 120) String idempotencyKey
    ) {
    }

    public record UpdateApplicationRequest(
            UUID resumeId,
            UUID resumeVersionId,
            UUID coverLetterId,
            UUID generatedResumeId,
            @Size(max = 5000) String notes
    ) {
    }

    public record UpdateApplicationStatusRequest(
            @NotBlank @Size(max = 32) String status,
            @Size(max = 5000) String note,
            Boolean confirmSubmit
    ) {
    }

    public record UpsertAnswerRequest(
            @NotBlank @Size(max = 4000) String question,
            @Size(max = 10000) String answer
    ) {
    }

    public record AnswerResponse(
            UUID id,
            UUID applicationId,
            String question,
            String answer
    ) {
    }

    public record StatusHistoryResponse(
            UUID id,
            String fromStatus,
            String toStatus,
            UUID changedBy,
            Instant createdAt
    ) {
    }

    public record ApplicationResponse(
            UUID id,
            UUID userId,
            UUID jobId,
            UUID resumeId,
            UUID resumeVersionId,
            UUID coverLetterId,
            UUID generatedResumeId,
            String status,
            Instant submittedAt,
            String notes,
            long version,
            List<AnswerResponse> answers,
            List<StatusHistoryResponse> statusHistory
    ) {
    }

    public record CreateGeneratedDocumentRequest(
            @NotBlank @Size(max = 200) String title,
            @NotBlank String content,
            UUID applicationId,
            UUID resumeId,
            @Size(max = 1000) String storagePath
    ) {
    }

    public record GeneratedResumeResponse(
            UUID id,
            UUID userId,
            UUID applicationId,
            UUID resumeId,
            String title,
            String content,
            String storagePath
    ) {
    }

    public record CoverLetterResponse(
            UUID id,
            UUID userId,
            UUID applicationId,
            String title,
            String content,
            String storagePath
    ) {
    }
}
