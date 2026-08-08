package com.autojobapply.application.service;

import com.autojobapply.application.domain.ApplicationAnswer;
import com.autojobapply.application.domain.ApplicationStatusHistory;
import com.autojobapply.application.domain.ApplicationStatusMachine;
import com.autojobapply.application.domain.CoverLetter;
import com.autojobapply.application.domain.GeneratedResume;
import com.autojobapply.application.domain.JobApplication;
import com.autojobapply.application.dto.ApplicationDtos.AnswerResponse;
import com.autojobapply.application.dto.ApplicationDtos.ApplicationResponse;
import com.autojobapply.application.dto.ApplicationDtos.CoverLetterResponse;
import com.autojobapply.application.dto.ApplicationDtos.CreateApplicationRequest;
import com.autojobapply.application.dto.ApplicationDtos.CreateGeneratedDocumentRequest;
import com.autojobapply.application.dto.ApplicationDtos.GeneratedResumeResponse;
import com.autojobapply.application.dto.ApplicationDtos.StatusHistoryResponse;
import com.autojobapply.application.dto.ApplicationDtos.UpdateApplicationRequest;
import com.autojobapply.application.dto.ApplicationDtos.UpdateApplicationStatusRequest;
import com.autojobapply.application.dto.ApplicationDtos.UpsertAnswerRequest;
import com.autojobapply.application.repository.ApplicationAnswerRepository;
import com.autojobapply.application.repository.ApplicationStatusHistoryRepository;
import com.autojobapply.application.repository.CoverLetterRepository;
import com.autojobapply.application.repository.GeneratedResumeRepository;
import com.autojobapply.application.repository.JobApplicationRepository;
import com.autojobapply.common.audit.AuditService;
import com.autojobapply.common.exception.Exceptions;
import com.autojobapply.common.metrics.AppMetrics;
import com.autojobapply.common.security.SecurityUtils;
import com.autojobapply.job.repository.JobRepository;
import com.autojobapply.resume.repository.ResumeRepository;
import com.autojobapply.resume.repository.ResumeVersionRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class ApplicationService {

    private final JobApplicationRepository applicationRepository;
    private final ApplicationStatusHistoryRepository historyRepository;
    private final ApplicationAnswerRepository answerRepository;
    private final GeneratedResumeRepository generatedResumeRepository;
    private final CoverLetterRepository coverLetterRepository;
    private final JobRepository jobRepository;
    private final ResumeRepository resumeRepository;
    private final ResumeVersionRepository resumeVersionRepository;
    private final AuditService auditService;
    private final ApplicationCreateWriter applicationCreateWriter;
    private final AppMetrics appMetrics;

    public ApplicationService(
            JobApplicationRepository applicationRepository,
            ApplicationStatusHistoryRepository historyRepository,
            ApplicationAnswerRepository answerRepository,
            GeneratedResumeRepository generatedResumeRepository,
            CoverLetterRepository coverLetterRepository,
            JobRepository jobRepository,
            ResumeRepository resumeRepository,
            ResumeVersionRepository resumeVersionRepository,
            AuditService auditService,
            ApplicationCreateWriter applicationCreateWriter,
            AppMetrics appMetrics
    ) {
        this.applicationRepository = applicationRepository;
        this.historyRepository = historyRepository;
        this.answerRepository = answerRepository;
        this.generatedResumeRepository = generatedResumeRepository;
        this.coverLetterRepository = coverLetterRepository;
        this.jobRepository = jobRepository;
        this.resumeRepository = resumeRepository;
        this.resumeVersionRepository = resumeVersionRepository;
        this.auditService = auditService;
        this.applicationCreateWriter = applicationCreateWriter;
        this.appMetrics = appMetrics;
    }

    @Transactional(readOnly = true)
    public List<ApplicationResponse> listMine() {
        return applicationRepository.findByUserIdOrderByCreatedAtDesc(SecurityUtils.currentUserId())
                .stream()
                .map(app -> toApplication(app, false))
                .toList();
    }

    @Transactional(readOnly = true)
    public ApplicationResponse get(UUID applicationId) {
        return toApplication(requireOwnedApplication(applicationId), true);
    }

    @Transactional
    public ApplicationResponse create(CreateApplicationRequest request) {
        UUID userId = SecurityUtils.currentUserId();
        if (request.idempotencyKey() != null && !request.idempotencyKey().isBlank()) {
            var existing = applicationRepository.findByUserIdAndIdempotencyKey(userId, request.idempotencyKey().trim());
            if (existing.isPresent()) {
                return toApplication(existing.get(), true);
            }
        }
        var active = applicationRepository.findActiveByUserIdAndJobId(userId, request.jobId());
        if (active.isPresent()) {
            return toApplication(active.get(), true);
        }
        if (!jobRepository.existsById(request.jobId())) {
            throw Exceptions.notFound("Job not found");
        }
        validateOwnedResume(request.resumeId(), userId);
        validateOwnedResumeVersion(request.resumeVersionId(), userId);

        try {
            JobApplication saved = applicationCreateWriter.insert(userId, request);
            appMetrics.applicationCreated();
            return toApplication(saved, true);
        } catch (DataIntegrityViolationException ex) {
            return resolveDuplicate(userId, request);
        }
    }

    private ApplicationResponse resolveDuplicate(UUID userId, CreateApplicationRequest request) {
        return applicationRepository.findActiveByUserIdAndJobId(userId, request.jobId())
                .or(() -> request.idempotencyKey() == null || request.idempotencyKey().isBlank()
                        ? java.util.Optional.empty()
                        : applicationRepository.findByUserIdAndIdempotencyKey(userId, request.idempotencyKey().trim()))
                .map(app -> toApplication(app, true))
                .orElseThrow(() -> Exceptions.conflict("Duplicate application request"));
    }

    @Transactional
    public ApplicationResponse update(UUID applicationId, UpdateApplicationRequest request) {
        JobApplication application = requireOwnedApplication(applicationId);
        if ("SUBMITTED".equals(application.getStatus()) || "WITHDRAWN".equals(application.getStatus())
                || "REJECTED".equals(application.getStatus()) || "OFFER".equals(application.getStatus())) {
            throw Exceptions.badRequest("Application can no longer be edited in status " + application.getStatus());
        }
        UUID userId = application.getUserId();
        if (request.resumeId() != null) {
            validateOwnedResume(request.resumeId(), userId);
            application.setResumeId(request.resumeId());
        }
        if (request.resumeVersionId() != null) {
            validateOwnedResumeVersion(request.resumeVersionId(), userId);
            application.setResumeVersionId(request.resumeVersionId());
        }
        if (request.coverLetterId() != null) {
            application.setCoverLetterId(request.coverLetterId());
        }
        if (request.generatedResumeId() != null) {
            application.setGeneratedResumeId(request.generatedResumeId());
        }
        if (request.notes() != null) {
            application.setNotes(request.notes());
        }
        try {
            return toApplication(applicationRepository.saveAndFlush(application), true);
        } catch (ObjectOptimisticLockingFailureException ex) {
            throw Exceptions.conflict("Application was modified concurrently; retry the request");
        }
    }

    @Transactional
    public ApplicationResponse updateStatus(UUID applicationId, UpdateApplicationStatusRequest request) {
        JobApplication application = requireOwnedApplication(applicationId);
        String next = request.status().trim().toUpperCase();
        String previous = application.getStatus();
        if (!ApplicationStatusMachine.canTransition(previous, next)) {
            appMetrics.applicationTransitionRejected();
            throw Exceptions.badRequest("Invalid status transition from " + previous + " to " + next);
        }
        if (ApplicationStatusMachine.requiresExplicitSubmit(previous, next)
                && !Boolean.TRUE.equals(request.confirmSubmit())) {
            appMetrics.applicationTransitionRejected();
            throw Exceptions.badRequest("Submitting an application requires confirmSubmit=true");
        }
        if ("SUBMITTED".equals(next) && application.getSubmittedAt() == null) {
            application.setSubmittedAt(Instant.now());
        }
        application.setStatus(next);
        try {
            JobApplication saved = applicationRepository.saveAndFlush(application);
            ApplicationStatusHistory history = new ApplicationStatusHistory(
                    saved.getId(), saved.getUserId(), previous, next, SecurityUtils.currentUserId()
            );
            historyRepository.save(history);
            auditService.record(saved.getUserId(), "APPLICATION_STATUS_CHANGED", "application", saved.getId(), Map.of(
                    "from", previous == null ? "" : previous,
                    "to", next,
                    "note", request.note() == null ? "" : request.note()
            ));
            if ("SUBMITTED".equals(next) && !next.equals(previous)) {
                appMetrics.applicationSubmitted();
            }
            return toApplication(saved, true);
        } catch (ObjectOptimisticLockingFailureException ex) {
            throw Exceptions.conflict("Application was modified concurrently; retry the request");
        }
    }

    @Transactional
    public AnswerResponse addAnswer(UUID applicationId, UpsertAnswerRequest request) {
        JobApplication application = requireOwnedApplication(applicationId);
        ApplicationAnswer answer = new ApplicationAnswer(
                application.getId(),
                application.getUserId(),
                request.question().trim(),
                request.answer()
        );
        answer = answerRepository.save(answer);
        return new AnswerResponse(answer.getId(), answer.getApplicationId(), answer.getQuestion(), answer.getAnswer());
    }

    @Transactional(readOnly = true)
    public GeneratedResumeResponse getGeneratedResume(UUID id) {
        GeneratedResume doc = generatedResumeRepository.findById(id)
                .orElseThrow(() -> Exceptions.notFound("Generated resume not found"));
        SecurityUtils.requireSelfOrAdmin(doc.getUserId());
        return toGenerated(doc);
    }

    @Transactional
    public GeneratedResumeResponse createGeneratedResume(CreateGeneratedDocumentRequest request) {
        UUID userId = SecurityUtils.currentUserId();
        validateApplicationOwnership(request.applicationId(), userId);
        GeneratedResume doc = new GeneratedResume(userId, request.title().trim(), request.content());
        doc.setApplicationId(request.applicationId());
        doc.setResumeId(request.resumeId());
        doc.setStoragePath(request.storagePath());
        return toGenerated(generatedResumeRepository.save(doc));
    }

    @Transactional(readOnly = true)
    public CoverLetterResponse getCoverLetter(UUID id) {
        CoverLetter doc = coverLetterRepository.findById(id)
                .orElseThrow(() -> Exceptions.notFound("Cover letter not found"));
        SecurityUtils.requireSelfOrAdmin(doc.getUserId());
        return toCoverLetter(doc);
    }

    @Transactional
    public CoverLetterResponse createCoverLetter(CreateGeneratedDocumentRequest request) {
        UUID userId = SecurityUtils.currentUserId();
        validateApplicationOwnership(request.applicationId(), userId);
        CoverLetter doc = new CoverLetter(userId, request.title().trim(), request.content());
        doc.setApplicationId(request.applicationId());
        doc.setStoragePath(request.storagePath());
        return toCoverLetter(coverLetterRepository.save(doc));
    }

    private void validateOwnedResume(UUID resumeId, UUID userId) {
        if (resumeId == null) {
            return;
        }
        resumeRepository.findByIdAndUserId(resumeId, userId)
                .orElseThrow(() -> Exceptions.badRequest("Resume not found for current user"));
    }

    private void validateOwnedResumeVersion(UUID resumeVersionId, UUID userId) {
        if (resumeVersionId == null) {
            return;
        }
        resumeVersionRepository.findByIdAndUserId(resumeVersionId, userId)
                .orElseThrow(() -> Exceptions.badRequest("Resume version not found for current user"));
    }

    private void validateApplicationOwnership(UUID applicationId, UUID userId) {
        if (applicationId == null) {
            return;
        }
        applicationRepository.findByIdAndUserId(applicationId, userId)
                .orElseThrow(() -> Exceptions.badRequest("Application not found for current user"));
    }

    private JobApplication requireOwnedApplication(UUID applicationId) {
        JobApplication application = applicationRepository.findById(applicationId)
                .orElseThrow(() -> Exceptions.notFound("Application not found"));
        SecurityUtils.requireSelfOrAdmin(application.getUserId());
        return application;
    }

    private ApplicationResponse toApplication(JobApplication application, boolean includeDetails) {
        List<AnswerResponse> answers = List.of();
        List<StatusHistoryResponse> history = List.of();
        if (includeDetails) {
            answers = answerRepository.findByApplicationIdAndUserIdOrderByCreatedAtAsc(
                            application.getId(), application.getUserId()
                    ).stream()
                    .map(a -> new AnswerResponse(a.getId(), a.getApplicationId(), a.getQuestion(), a.getAnswer()))
                    .toList();
            history = historyRepository.findByApplicationIdAndUserIdOrderByCreatedAtAsc(
                            application.getId(), application.getUserId()
                    ).stream()
                    .map(h -> new StatusHistoryResponse(
                            h.getId(), h.getFromStatus(), h.getToStatus(), h.getChangedBy(), h.getCreatedAt()
                    ))
                    .toList();
        }
        return new ApplicationResponse(
                application.getId(),
                application.getUserId(),
                application.getJobId(),
                application.getResumeId(),
                application.getResumeVersionId(),
                application.getCoverLetterId(),
                application.getGeneratedResumeId(),
                application.getStatus(),
                application.getSubmittedAt(),
                application.getNotes(),
                application.getVersion(),
                answers,
                history
        );
    }

    private GeneratedResumeResponse toGenerated(GeneratedResume doc) {
        return new GeneratedResumeResponse(
                doc.getId(),
                doc.getUserId(),
                doc.getApplicationId(),
                doc.getResumeId(),
                doc.getTitle(),
                doc.getContent(),
                doc.getStoragePath()
        );
    }

    private CoverLetterResponse toCoverLetter(CoverLetter doc) {
        return new CoverLetterResponse(
                doc.getId(),
                doc.getUserId(),
                doc.getApplicationId(),
                doc.getTitle(),
                doc.getContent(),
                doc.getStoragePath()
        );
    }
}
