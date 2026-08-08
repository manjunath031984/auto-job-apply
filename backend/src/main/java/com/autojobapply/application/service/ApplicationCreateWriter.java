package com.autojobapply.application.service;

import com.autojobapply.application.domain.ApplicationStatusHistory;
import com.autojobapply.application.domain.JobApplication;
import com.autojobapply.application.dto.ApplicationDtos.CreateApplicationRequest;
import com.autojobapply.application.repository.ApplicationStatusHistoryRepository;
import com.autojobapply.application.repository.JobApplicationRepository;
import com.autojobapply.common.audit.AuditService;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.UUID;

@Component
public class ApplicationCreateWriter {

    private final JobApplicationRepository applicationRepository;
    private final ApplicationStatusHistoryRepository historyRepository;
    private final AuditService auditService;

    public ApplicationCreateWriter(
            JobApplicationRepository applicationRepository,
            ApplicationStatusHistoryRepository historyRepository,
            AuditService auditService
    ) {
        this.applicationRepository = applicationRepository;
        this.historyRepository = historyRepository;
        this.auditService = auditService;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public JobApplication insert(UUID userId, CreateApplicationRequest request) {
        JobApplication application = new JobApplication(userId, request.jobId());
        application.setResumeId(request.resumeId());
        application.setResumeVersionId(request.resumeVersionId());
        application.setCoverLetterId(request.coverLetterId());
        application.setGeneratedResumeId(request.generatedResumeId());
        application.setNotes(request.notes());
        if (request.idempotencyKey() != null && !request.idempotencyKey().isBlank()) {
            application.setIdempotencyKey(request.idempotencyKey().trim());
        }
        JobApplication saved = applicationRepository.saveAndFlush(application);
        historyRepository.save(new ApplicationStatusHistory(
                saved.getId(), userId, null, saved.getStatus(), userId
        ));
        auditService.record(userId, "APPLICATION_CREATED", "application", saved.getId(), Map.of(
                "jobId", saved.getJobId().toString(),
                "status", saved.getStatus()
        ));
        return saved;
    }
}
