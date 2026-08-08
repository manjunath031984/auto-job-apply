package com.autojobapply.ai.service;

import com.autojobapply.ai.client.ChatClient;
import com.autojobapply.ai.client.EmbeddingClient;
import com.autojobapply.ai.guardrail.FactualConsistencyGuard;
import com.autojobapply.ai.guardrail.PromptInjectionGuard;
import com.autojobapply.ai.prompt.PromptTemplate;
import com.autojobapply.ai.prompt.PromptTemplateService;
import com.autojobapply.application.domain.CoverLetter;
import com.autojobapply.application.domain.GeneratedResume;
import com.autojobapply.application.dto.ApplicationDtos.CoverLetterResponse;
import com.autojobapply.application.dto.ApplicationDtos.GeneratedResumeResponse;
import com.autojobapply.application.repository.CoverLetterRepository;
import com.autojobapply.application.repository.GeneratedResumeRepository;
import com.autojobapply.common.exception.ApiException;
import com.autojobapply.common.exception.Exceptions;
import com.autojobapply.common.metrics.AppMetrics;
import com.autojobapply.common.security.SecurityUtils;
import com.autojobapply.job.domain.Job;
import com.autojobapply.job.repository.JobRepository;
import com.autojobapply.resume.domain.Resume;
import com.autojobapply.resume.domain.ResumeVersion;
import com.autojobapply.resume.repository.ResumeRepository;
import com.autojobapply.resume.repository.ResumeVersionRepository;
import com.autojobapply.resume.vector.ResumeEmbeddingRepository;
import com.autojobapply.resume.vector.ResumeEmbeddingRepository.SimilarChunk;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class DocumentGenerationService {

    private final JobRepository jobRepository;
    private final ResumeRepository resumeRepository;
    private final ResumeVersionRepository resumeVersionRepository;
    private final GeneratedResumeRepository generatedResumeRepository;
    private final CoverLetterRepository coverLetterRepository;
    private final EmbeddingClient embeddingClient;
    private final ChatClient chatClient;
    private final PromptTemplateService promptTemplateService;
    private final ResumeEmbeddingRepository embeddingRepository;
    private final ObjectMapper objectMapper;
    private final AppMetrics appMetrics;

    public DocumentGenerationService(
            JobRepository jobRepository,
            ResumeRepository resumeRepository,
            ResumeVersionRepository resumeVersionRepository,
            GeneratedResumeRepository generatedResumeRepository,
            CoverLetterRepository coverLetterRepository,
            EmbeddingClient embeddingClient,
            ChatClient chatClient,
            PromptTemplateService promptTemplateService,
            ResumeEmbeddingRepository embeddingRepository,
            ObjectMapper objectMapper,
            AppMetrics appMetrics
    ) {
        this.jobRepository = jobRepository;
        this.resumeRepository = resumeRepository;
        this.resumeVersionRepository = resumeVersionRepository;
        this.generatedResumeRepository = generatedResumeRepository;
        this.coverLetterRepository = coverLetterRepository;
        this.embeddingClient = embeddingClient;
        this.chatClient = chatClient;
        this.promptTemplateService = promptTemplateService;
        this.embeddingRepository = embeddingRepository;
        this.objectMapper = objectMapper;
        this.appMetrics = appMetrics;
    }

    @Transactional
    public GeneratedResumeResponse generateCustomResume(UUID jobId, UUID resumeId, UUID applicationId) {
        UUID userId = SecurityUtils.currentUserId();
        Job job = requireAccessibleJob(jobId);
        Resume resume = resumeRepository.findByIdAndUserId(resumeId, userId)
                .orElseThrow(() -> Exceptions.notFound("Resume not found"));
        String trustedContext = buildTrustedContext(userId, resume, job);

        PromptTemplate template = promptTemplateService.requireActive("RESUME_CUSTOMIZE");
        String userPrompt = template.renderUserPrompt(Map.of(
                "jobTitle", nullToEmpty(job.getTitle()),
                "company", nullToEmpty(job.getCompany()),
                "requiredSkills", String.join(", ", job.getSkills() == null ? List.of() : job.getSkills()),
                "context", trustedContext
        ));

        Map<String, Object> parsed = completeJson(template.getSystemPrompt(), userPrompt);
        List<String> skills = FactualConsistencyGuard.filterSupportedClaims(
                FactualConsistencyGuard.asStringList(parsed.get("relevantSkills")), trustedContext
        );
        List<String> bullets = FactualConsistencyGuard.filterSupportedClaims(
                FactualConsistencyGuard.asStringList(parsed.get("experienceBullets")), trustedContext
        );
        List<String> keywords = FactualConsistencyGuard.filterSupportedClaims(
                FactualConsistencyGuard.asStringList(parsed.get("atsKeywords")), trustedContext
        );
        String summary = String.valueOf(parsed.getOrDefault("summary", "")).trim();
        if (!summary.isBlank() && !FactualConsistencyGuard.isSupported(summary, trustedContext.toLowerCase())) {
            summary = "Summary unavailable from verified resume context.";
        }
        if (summary.isBlank()) {
            summary = "Summary unavailable from verified resume context.";
        }

        String content = """
                Summary:
                %s

                Relevant Skills:
                %s

                Experience:
                %s

                ATS Keywords:
                %s
                """.formatted(
                summary,
                skills.isEmpty() ? "Unavailable" : String.join(", ", skills),
                bullets.isEmpty() ? "Unavailable" : bullets.stream().map(b -> "- " + b).collect(Collectors.joining("\n")),
                keywords.isEmpty() ? "Unavailable" : String.join(", ", keywords)
        );

        GeneratedResume doc = new GeneratedResume(userId, "Customized Resume for " + job.getTitle(), content);
        doc.setApplicationId(applicationId);
        doc.setResumeId(resumeId);
        return toGenerated(generatedResumeRepository.save(doc));
    }

    @Transactional
    public CoverLetterResponse generateCoverLetter(UUID jobId, UUID resumeId, UUID applicationId) {
        UUID userId = SecurityUtils.currentUserId();
        Job job = requireAccessibleJob(jobId);
        Resume resume = resumeRepository.findByIdAndUserId(resumeId, userId)
                .orElseThrow(() -> Exceptions.notFound("Resume not found"));
        String trustedContext = buildTrustedContext(userId, resume, job);

        PromptTemplate template = promptTemplateService.requireActive("COVER_LETTER");
        String userPrompt = template.renderUserPrompt(Map.of(
                "jobTitle", nullToEmpty(job.getTitle()),
                "company", nullToEmpty(job.getCompany()),
                "jobSummary", nullToEmpty(job.getDescription()),
                "context", trustedContext
        ));
        Map<String, Object> parsed = completeJson(template.getSystemPrompt(), userPrompt);
        String title = String.valueOf(parsed.getOrDefault("title", "Cover Letter")).trim();
        String content = String.valueOf(parsed.getOrDefault("content", "")).trim();
        if (content.isBlank()) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "AI_MALFORMED_RESPONSE", "Cover letter generation returned empty content");
        }
        if (!FactualConsistencyGuard.isSupported(content, trustedContext.toLowerCase())) {
            content = "A personalized cover letter could not be generated from verified resume facts alone. "
                    + "Please review your resume context and try again.";
        }

        CoverLetter letter = new CoverLetter(userId, title, content);
        letter.setApplicationId(applicationId);
        return toCover(coverLetterRepository.save(letter));
    }

    private Map<String, Object> completeJson(String systemPrompt, String userPrompt) {
        try {
            return appMetrics.timeAi(() -> {
                String raw = chatClient.complete(systemPrompt, userPrompt);
                Map<String, Object> parsed = FactualConsistencyGuard.parseObject(objectMapper, raw);
                appMetrics.aiSuccess();
                return parsed;
            });
        } catch (IllegalArgumentException ex) {
            appMetrics.aiFailure();
            throw new ApiException(HttpStatus.BAD_GATEWAY, "AI_MALFORMED_RESPONSE", "AI provider returned malformed JSON");
        } catch (RuntimeException ex) {
            appMetrics.aiFailure();
            throw ex;
        }
    }

    private String buildTrustedContext(UUID userId, Resume resume, Job job) {
        ResumeVersion version = resumeVersionRepository.findByResumeIdAndUserIdOrderByVersionNumberDesc(resume.getId(), userId)
                .stream()
                .findFirst()
                .orElseThrow(() -> Exceptions.badRequest("Resume has no processed versions"));
        String query = nullToEmpty(job.getTitle()) + "\n" + nullToEmpty(job.getDescription());
        float[] embedding = embeddingClient.embedOne(query);
        List<SimilarChunk> chunks = embeddingRepository.similaritySearch(
                userId, embedding, 10, 0.0, resume.getId(), null
        );
        String retrieved = chunks.stream()
                .map(c -> PromptInjectionGuard.wrapUntrustedDocument(c.content()))
                .collect(Collectors.joining("\n\n"));
        String base = version.getContentText() == null ? "" : version.getContentText();
        return PromptInjectionGuard.wrapUntrustedDocument(base) + "\n\n" + retrieved;
    }

    private Job requireAccessibleJob(UUID jobId) {
        Job job = jobRepository.findById(jobId).orElseThrow(() -> Exceptions.notFound("Job not found"));
        if (job.getCreatedByUserId() != null) {
            SecurityUtils.requireSelfOrAdmin(job.getCreatedByUserId());
        }
        return job;
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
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

    private CoverLetterResponse toCover(CoverLetter doc) {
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
