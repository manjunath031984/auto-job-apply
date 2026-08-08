package com.autojobapply.matching.service;

import com.autojobapply.ai.client.ChatClient;
import com.autojobapply.ai.client.EmbeddingClient;
import com.autojobapply.ai.guardrail.FactualConsistencyGuard;
import com.autojobapply.ai.prompt.PromptTemplate;
import com.autojobapply.ai.prompt.PromptTemplateService;
import com.autojobapply.common.exception.Exceptions;
import com.autojobapply.common.security.SecurityUtils;
import com.autojobapply.job.domain.Job;
import com.autojobapply.job.repository.JobRepository;
import com.autojobapply.matching.domain.JobMatch;
import com.autojobapply.matching.dto.MatchingDtos.MatchJobRequest;
import com.autojobapply.matching.dto.MatchingDtos.MatchResponse;
import com.autojobapply.matching.repository.JobMatchRepository;
import com.autojobapply.matching.scoring.DeterministicMatchScorer;
import com.autojobapply.matching.scoring.DeterministicMatchScorer.MatchBreakdown;
import com.autojobapply.resume.domain.Resume;
import com.autojobapply.resume.domain.ResumeSection;
import com.autojobapply.resume.domain.ResumeVersion;
import com.autojobapply.resume.repository.ResumeRepository;
import com.autojobapply.resume.repository.ResumeSectionRepository;
import com.autojobapply.resume.repository.ResumeVersionRepository;
import com.autojobapply.resume.vector.ResumeEmbeddingRepository;
import com.autojobapply.resume.vector.ResumeEmbeddingRepository.SimilarChunk;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class JobMatchingService {

    private final JobRepository jobRepository;
    private final ResumeRepository resumeRepository;
    private final ResumeVersionRepository resumeVersionRepository;
    private final ResumeSectionRepository resumeSectionRepository;
    private final JobMatchRepository jobMatchRepository;
    private final EmbeddingClient embeddingClient;
    private final ChatClient chatClient;
    private final PromptTemplateService promptTemplateService;
    private final ResumeEmbeddingRepository embeddingRepository;
    private final ObjectMapper objectMapper;

    public JobMatchingService(
            JobRepository jobRepository,
            ResumeRepository resumeRepository,
            ResumeVersionRepository resumeVersionRepository,
            ResumeSectionRepository resumeSectionRepository,
            JobMatchRepository jobMatchRepository,
            EmbeddingClient embeddingClient,
            ChatClient chatClient,
            PromptTemplateService promptTemplateService,
            ResumeEmbeddingRepository embeddingRepository,
            ObjectMapper objectMapper
    ) {
        this.jobRepository = jobRepository;
        this.resumeRepository = resumeRepository;
        this.resumeVersionRepository = resumeVersionRepository;
        this.resumeSectionRepository = resumeSectionRepository;
        this.jobMatchRepository = jobMatchRepository;
        this.embeddingClient = embeddingClient;
        this.chatClient = chatClient;
        this.promptTemplateService = promptTemplateService;
        this.embeddingRepository = embeddingRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public MatchResponse match(MatchJobRequest request) {
        UUID userId = SecurityUtils.currentUserId();
        Job job = jobRepository.findById(request.jobId()).orElseThrow(() -> Exceptions.notFound("Job not found"));
        if (job.getCreatedByUserId() != null) {
            SecurityUtils.requireSelfOrAdmin(job.getCreatedByUserId());
        }
        Resume resume = resumeRepository.findByIdAndUserId(request.resumeId(), userId)
                .orElseThrow(() -> Exceptions.notFound("Resume not found"));

        ResumeVersion version = resumeVersionRepository.findByResumeIdAndUserIdOrderByVersionNumberDesc(resume.getId(), userId)
                .stream()
                .findFirst()
                .orElseThrow(() -> Exceptions.badRequest("Resume has no processed versions"));
        String resumeText = version.getContentText() == null ? "" : version.getContentText();
        List<String> resumeSkills = extractResumeSkills(version);

        List<String> requiredSkills = new ArrayList<>(job.getSkills() == null ? List.of() : job.getSkills());
        requiredSkills.addAll(extractRequirementsFromJob(job));
        requiredSkills = requiredSkills.stream().distinct().toList();

        String query = (job.getTitle() == null ? "" : job.getTitle()) + "\n"
                + (job.getDescription() == null ? "" : job.getDescription());
        float[] embedding = embeddingClient.embedOne(query);
        List<SimilarChunk> similar = embeddingRepository.similaritySearch(
                userId, embedding, 8, 0.0, resume.getId(), null
        );
        double semantic = similar.isEmpty()
                ? 0.0
                : similar.stream().mapToDouble(SimilarChunk::similarity).average().orElse(0.0);

        MatchBreakdown breakdown = DeterministicMatchScorer.score(
                requiredSkills,
                resumeSkills,
                resumeText,
                job.getExperienceYears(),
                semantic
        );

        JobMatch match = new JobMatch(userId, job.getId(), resume.getId());
        match.setScore(breakdown.overallScore());
        match.setSkillScore(breakdown.skillScore());
        match.setExperienceMatch(breakdown.experienceMatch());
        match.setSemanticScore(breakdown.semanticScore());
        match.setMatchedSkills(breakdown.matchedSkills());
        match.setMissingSkills(breakdown.missingSkills());
        match.setStrengths(breakdown.strengths());
        match.setGaps(breakdown.gaps());
        match.setRecommendation(breakdown.recommendation());
        match.setRationale("Deterministic score combines skill overlap, experience fit, and semantic similarity.");
        Map<String, Object> details = new HashMap<>();
        details.put("inferredCandidateYears", breakdown.inferredCandidateYears());
        details.put("extractedRequiredSkills", requiredSkills);
        details.put("topChunkIds", similar.stream().map(s -> s.chunkId().toString()).toList());
        match.setDetails(details);
        match = jobMatchRepository.save(match);
        return toResponse(match, requiredSkills);
    }

    @Transactional(readOnly = true)
    public MatchResponse get(UUID matchId) {
        JobMatch match = jobMatchRepository.findById(matchId)
                .orElseThrow(() -> Exceptions.notFound("Match not found"));
        SecurityUtils.requireSelfOrAdmin(match.getUserId());
        @SuppressWarnings("unchecked")
        List<String> extracted = (List<String>) match.getDetails().getOrDefault("extractedRequiredSkills", List.of());
        return toResponse(match, extracted);
    }

    @Transactional(readOnly = true)
    public List<MatchResponse> listMine() {
        return jobMatchRepository.findByUserIdOrderByCreatedAtDesc(SecurityUtils.currentUserId()).stream()
                .map(match -> {
                    @SuppressWarnings("unchecked")
                    List<String> extracted = (List<String>) match.getDetails().getOrDefault("extractedRequiredSkills", List.of());
                    return toResponse(match, extracted);
                })
                .toList();
    }

    private List<String> extractResumeSkills(ResumeVersion version) {
        List<ResumeSection> sections = resumeSectionRepository.findByResumeVersionIdAndUserIdOrderBySortOrderAsc(
                version.getId(), version.getUserId()
        );
        List<String> skills = new ArrayList<>();
        for (ResumeSection section : sections) {
            if ("SKILLS".equalsIgnoreCase(section.getSectionType())) {
                for (String part : section.getContent().split("[,;/\\|\\n]")) {
                    if (!part.isBlank()) {
                        skills.add(part.trim());
                    }
                }
            }
        }
        return skills;
    }

    private List<String> extractRequirementsFromJob(Job job) {
        if (job.getDescription() == null || job.getDescription().isBlank()) {
            return List.of();
        }
        try {
            PromptTemplate template = promptTemplateService.requireActive("REQUIREMENT_EXTRACTION");
            String userPrompt = template.renderUserPrompt(Map.of("jobDescription", job.getDescription()));
            String raw = chatClient.complete(template.getSystemPrompt(), userPrompt);
            Map<String, Object> parsed = FactualConsistencyGuard.parseObject(objectMapper, raw);
            return FactualConsistencyGuard.asStringList(parsed.get("requiredSkills"));
        } catch (RuntimeException ex) {
            return List.of();
        }
    }

    private MatchResponse toResponse(JobMatch match, List<String> extractedRequiredSkills) {
        return new MatchResponse(
                match.getId(),
                match.getUserId(),
                match.getJobId(),
                match.getResumeId(),
                match.getScore(),
                match.getSkillScore(),
                match.getExperienceMatch(),
                match.getSemanticScore(),
                match.getMatchedSkills(),
                match.getMissingSkills(),
                match.getStrengths(),
                match.getGaps(),
                match.getRecommendation(),
                match.getRationale(),
                extractedRequiredSkills
        );
    }
}
