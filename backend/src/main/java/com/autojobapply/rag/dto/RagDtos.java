package com.autojobapply.rag.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public final class RagDtos {

    private RagDtos() {
    }

    public record RagQueryRequest(
            @NotBlank @Size(max = 4000) String question,
            UUID resumeId,
            @Size(max = 64) String sectionType,
            @Min(1) @Max(50) Integer topK,
            @Min(0) @Max(1) Double similarityThreshold,
            Boolean includeAnswer
    ) {
    }

    public record SourceReference(
            UUID chunkId,
            UUID resumeVersionId,
            int chunkIndex,
            double similarity,
            String excerpt
    ) {
    }

    public record RagQueryResponse(
            String answer,
            boolean unavailable,
            List<SourceReference> sources,
            String warning
    ) {
    }
}
