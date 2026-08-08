package com.autojobapply.ai.controller;

import com.autojobapply.ai.service.DocumentGenerationService;
import com.autojobapply.application.dto.ApplicationDtos.CoverLetterResponse;
import com.autojobapply.application.dto.ApplicationDtos.GeneratedResumeResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/ai")
public class AiGenerationController {

    private final DocumentGenerationService documentGenerationService;

    public AiGenerationController(DocumentGenerationService documentGenerationService) {
        this.documentGenerationService = documentGenerationService;
    }

    @PostMapping("/resumes/customize")
    @ResponseStatus(HttpStatus.CREATED)
    public GeneratedResumeResponse customizeResume(@Valid @RequestBody GenerateDocumentRequest request) {
        return documentGenerationService.generateCustomResume(request.jobId(), request.resumeId(), request.applicationId());
    }

    @PostMapping("/cover-letters/generate")
    @ResponseStatus(HttpStatus.CREATED)
    public CoverLetterResponse generateCoverLetter(@Valid @RequestBody GenerateDocumentRequest request) {
        return documentGenerationService.generateCoverLetter(request.jobId(), request.resumeId(), request.applicationId());
    }

    public record GenerateDocumentRequest(
            @NotNull UUID jobId,
            @NotNull UUID resumeId,
            UUID applicationId
    ) {
    }
}
