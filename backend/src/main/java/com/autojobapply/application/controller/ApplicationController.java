package com.autojobapply.application.controller;

import com.autojobapply.application.dto.ApplicationDtos.AnswerResponse;
import com.autojobapply.application.dto.ApplicationDtos.ApplicationResponse;
import com.autojobapply.application.dto.ApplicationDtos.CoverLetterResponse;
import com.autojobapply.application.dto.ApplicationDtos.CreateApplicationRequest;
import com.autojobapply.application.dto.ApplicationDtos.CreateGeneratedDocumentRequest;
import com.autojobapply.application.dto.ApplicationDtos.GeneratedResumeResponse;
import com.autojobapply.application.dto.ApplicationDtos.UpdateApplicationRequest;
import com.autojobapply.application.dto.ApplicationDtos.UpdateApplicationStatusRequest;
import com.autojobapply.application.dto.ApplicationDtos.UpsertAnswerRequest;
import com.autojobapply.application.service.ApplicationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class ApplicationController {

    private final ApplicationService applicationService;

    public ApplicationController(ApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @GetMapping("/applications")
    public List<ApplicationResponse> list() {
        return applicationService.listMine();
    }

    @PostMapping("/applications")
    @ResponseStatus(HttpStatus.CREATED)
    public ApplicationResponse create(
            @Valid @RequestBody CreateApplicationRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey
    ) {
        CreateApplicationRequest effective = request;
        if ((request.idempotencyKey() == null || request.idempotencyKey().isBlank())
                && idempotencyKey != null && !idempotencyKey.isBlank()) {
            effective = new CreateApplicationRequest(
                    request.jobId(),
                    request.resumeId(),
                    request.resumeVersionId(),
                    request.coverLetterId(),
                    request.generatedResumeId(),
                    request.notes(),
                    idempotencyKey
            );
        }
        return applicationService.create(effective);
    }

    @GetMapping("/applications/{applicationId}")
    public ApplicationResponse get(@PathVariable UUID applicationId) {
        return applicationService.get(applicationId);
    }

    @PutMapping("/applications/{applicationId}")
    public ApplicationResponse update(
            @PathVariable UUID applicationId,
            @Valid @RequestBody UpdateApplicationRequest request
    ) {
        return applicationService.update(applicationId, request);
    }

    @PutMapping("/applications/{applicationId}/status")
    public ApplicationResponse updateStatus(
            @PathVariable UUID applicationId,
            @Valid @RequestBody UpdateApplicationStatusRequest request
    ) {
        return applicationService.updateStatus(applicationId, request);
    }

    @PostMapping("/applications/{applicationId}/answers")
    @ResponseStatus(HttpStatus.CREATED)
    public AnswerResponse addAnswer(
            @PathVariable UUID applicationId,
            @Valid @RequestBody UpsertAnswerRequest request
    ) {
        return applicationService.addAnswer(applicationId, request);
    }

    @PostMapping("/generated-resumes")
    @ResponseStatus(HttpStatus.CREATED)
    public GeneratedResumeResponse createGeneratedResume(@Valid @RequestBody CreateGeneratedDocumentRequest request) {
        return applicationService.createGeneratedResume(request);
    }

    @GetMapping("/generated-resumes/{id}")
    public GeneratedResumeResponse getGeneratedResume(@PathVariable UUID id) {
        return applicationService.getGeneratedResume(id);
    }

    @PostMapping("/cover-letters")
    @ResponseStatus(HttpStatus.CREATED)
    public CoverLetterResponse createCoverLetter(@Valid @RequestBody CreateGeneratedDocumentRequest request) {
        return applicationService.createCoverLetter(request);
    }

    @GetMapping("/cover-letters/{id}")
    public CoverLetterResponse getCoverLetter(@PathVariable UUID id) {
        return applicationService.getCoverLetter(id);
    }
}
