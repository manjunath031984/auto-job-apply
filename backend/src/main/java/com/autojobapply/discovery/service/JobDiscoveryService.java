package com.autojobapply.discovery.service;

import com.autojobapply.common.audit.AuditService;
import com.autojobapply.common.exception.Exceptions;
import com.autojobapply.common.security.SecurityUtils;
import com.autojobapply.discovery.domain.JobDiscoveryRun;
import com.autojobapply.discovery.dto.DiscoveryDtos.DiscoveryRunResponse;
import com.autojobapply.discovery.dto.DiscoveryDtos.RankedJob;
import com.autojobapply.discovery.dto.DiscoveryDtos.StartDiscoveryRequest;
import com.autojobapply.discovery.repository.JobDiscoveryRunRepository;
import com.autojobapply.discovery.source.PermittedJobSource;
import com.autojobapply.discovery.source.PermittedJobSource.DiscoveredJob;
import com.autojobapply.job.domain.Job;
import com.autojobapply.job.repository.JobRepository;
import com.autojobapply.matching.scoring.DeterministicMatchScorer;
import com.autojobapply.resume.domain.ResumeVersion;
import com.autojobapply.resume.repository.ResumeRepository;
import com.autojobapply.resume.repository.ResumeVersionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
public class JobDiscoveryService {

    private final JobDiscoveryRunRepository discoveryRunRepository;
    private final PermittedJobSource permittedJobSource;
    private final JobRepository jobRepository;
    private final ResumeRepository resumeRepository;
    private final ResumeVersionRepository resumeVersionRepository;
    private final AuditService auditService;

    public JobDiscoveryService(
            JobDiscoveryRunRepository discoveryRunRepository,
            PermittedJobSource permittedJobSource,
            JobRepository jobRepository,
            ResumeRepository resumeRepository,
            ResumeVersionRepository resumeVersionRepository,
            AuditService auditService
    ) {
        this.discoveryRunRepository = discoveryRunRepository;
        this.permittedJobSource = permittedJobSource;
        this.jobRepository = jobRepository;
        this.resumeRepository = resumeRepository;
        this.resumeVersionRepository = resumeVersionRepository;
        this.auditService = auditService;
    }

    @Transactional
    public DiscoveryRunResponse start(StartDiscoveryRequest request) {
        UUID userId = SecurityUtils.currentUserId();
        if (request.resumeId() != null) {
            resumeRepository.findByIdAndUserId(request.resumeId(), userId)
                    .orElseThrow(() -> Exceptions.notFound("Resume not found"));
        }

        JobDiscoveryRun run = new JobDiscoveryRun(
                userId,
                request.resumeId(),
                request.query(),
                permittedJobSource.sourceName()
        );
        run = discoveryRunRepository.save(run);

        Map<String, Object> pipeline = new LinkedHashMap<>();
        try {
            // DISCOVER — permitted sources only
            run.setStatus("DISCOVER");
            List<DiscoveredJob> discovered = permittedJobSource.discover(
                    request.query(),
                    request.limit() == null ? 10 : request.limit()
            );
            pipeline.put("discover", Map.of("count", discovered.size(), "source", permittedJobSource.sourceName()));

            // NORMALIZE
            run.setStatus("NORMALIZE");
            List<DiscoveredJob> normalized = discovered.stream()
                    .map(this::normalize)
                    .toList();
            pipeline.put("normalize", Map.of("count", normalized.size()));

            // DEDUPLICATE
            run.setStatus("DEDUPLICATE");
            List<DiscoveredJob> deduped = deduplicate(normalized);
            pipeline.put("deduplicate", Map.of("count", deduped.size()));

            // ANALYZE + persist as user-owned jobs for review
            run.setStatus("ANALYZE");
            List<Job> jobs = new ArrayList<>();
            for (DiscoveredJob item : deduped) {
                jobs.add(upsertJob(userId, item));
            }
            pipeline.put("analyze", Map.of("persistedJobs", jobs.size()));

            // MATCH + RANK against resume text when available
            run.setStatus("MATCH");
            String resumeText = loadResumeText(userId, request.resumeId());
            List<RankedJob> ranked = new ArrayList<>();
            for (Job job : jobs) {
                var breakdown = DeterministicMatchScorer.score(
                        job.getSkills(),
                        List.of(),
                        resumeText,
                        job.getExperienceYears(),
                        0.55
                );
                ranked.add(new RankedJob(
                        job.getId(),
                        job.getTitle(),
                        job.getCompany(),
                        job.getSourceUrl(),
                        breakdown.overallScore().doubleValue(),
                        breakdown.recommendation(),
                        breakdown.matchedSkills(),
                        breakdown.missingSkills()
                ));
            }
            ranked.sort(Comparator.comparingDouble(RankedJob::rankScore).reversed());
            pipeline.put("match", Map.of("count", ranked.size()));

            List<Map<String, Object>> rankedPayload = new ArrayList<>();
            for (RankedJob rankedJob : ranked) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("jobId", rankedJob.jobId().toString());
                row.put("title", rankedJob.title());
                row.put("company", rankedJob.company());
                row.put("sourceUrl", rankedJob.sourceUrl());
                row.put("rankScore", rankedJob.rankScore());
                row.put("recommendation", rankedJob.recommendation());
                row.put("matchedSkills", rankedJob.matchedSkills());
                row.put("missingSkills", rankedJob.missingSkills());
                rankedPayload.add(row);
            }
            run.setStatus("RANK");
            pipeline.put("rank", Map.of("topJobId", ranked.isEmpty() ? "" : ranked.getFirst().jobId().toString()));

            // USER_REVIEW — never auto-submit
            run.setStatus("USER_REVIEW");
            run.setDiscoveredCount(deduped.size());
            run.setMatchedCount(ranked.size());
            Map<String, Object> payload = new HashMap<>();
            payload.put("rankedJobs", rankedPayload);
            payload.put("autoSubmitDisabled", true);
            payload.put("reviewRequiredMessage", "User approval is mandatory before any application submission.");
            payload.put("pipeline", pipeline);
            run.setResultPayload(payload);
            run.setStatus("COMPLETED");
            run = discoveryRunRepository.save(run);

            auditService.record(userId, "JOB_DISCOVERY_COMPLETED", "job_discovery_run", run.getId(), Map.of(
                    "discovered", run.getDiscoveredCount(),
                    "matched", run.getMatchedCount()
            ));
            return toResponse(run, ranked, pipeline);
        } catch (RuntimeException ex) {
            run.setStatus("FAILED");
            run.setErrorMessage(ex.getMessage() == null ? "Discovery failed" : ex.getMessage());
            discoveryRunRepository.save(run);
            throw ex;
        }
    }

    @Transactional(readOnly = true)
    public DiscoveryRunResponse get(UUID runId) {
        JobDiscoveryRun run = discoveryRunRepository.findById(runId)
                .orElseThrow(() -> Exceptions.notFound("Discovery run not found"));
        SecurityUtils.requireSelfOrAdmin(run.getUserId());
        return toResponse(run, extractRanked(run), extractPipeline(run));
    }

    @Transactional(readOnly = true)
    public List<DiscoveryRunResponse> listMine() {
        return discoveryRunRepository.findByUserIdOrderByCreatedAtDesc(SecurityUtils.currentUserId())
                .stream()
                .map(run -> toResponse(run, extractRanked(run), extractPipeline(run)))
                .toList();
    }

    private DiscoveredJob normalize(DiscoveredJob job) {
        return new DiscoveredJob(
                job.externalId() == null ? null : job.externalId().trim(),
                job.title().trim(),
                job.company() == null ? null : job.company().trim(),
                job.location(),
                job.description(),
                job.skills() == null ? List.of() : job.skills().stream().map(String::trim).filter(s -> !s.isBlank()).toList(),
                job.experienceYears(),
                job.employmentType() == null ? null : job.employmentType().trim().toUpperCase(Locale.ROOT),
                job.sourceUrl()
        );
    }

    private List<DiscoveredJob> deduplicate(List<DiscoveredJob> jobs) {
        Map<String, DiscoveredJob> unique = new LinkedHashMap<>();
        for (DiscoveredJob job : jobs) {
            String key = (job.sourceUrl() != null ? job.sourceUrl() : "")
                    + "|" + job.title().toLowerCase(Locale.ROOT)
                    + "|" + (job.company() == null ? "" : job.company().toLowerCase(Locale.ROOT));
            unique.putIfAbsent(key, job);
        }
        return List.copyOf(unique.values());
    }

    private Job upsertJob(UUID userId, DiscoveredJob item) {
        return jobRepository.findByCreatedByUserIdAndSourceAndExternalId(
                        userId, permittedJobSource.sourceName(), item.externalId()
                )
                .orElseGet(() -> {
                    Job job = new Job(item.title(), userId);
                    job.setCompany(item.company());
                    job.setLocation(item.location());
                    job.setDescription(item.description());
                    job.setSkills(item.skills());
                    job.setExperienceYears(item.experienceYears());
                    job.setEmploymentType(item.employmentType());
                    job.setSource(permittedJobSource.sourceName());
                    job.setExternalId(item.externalId());
                    job.setSourceUrl(item.sourceUrl());
                    job.setUrl(item.sourceUrl());
                    return jobRepository.save(job);
                });
    }

    private String loadResumeText(UUID userId, UUID resumeId) {
        if (resumeId == null) {
            return "";
        }
        return resumeVersionRepository.findByResumeIdAndUserIdOrderByVersionNumberDesc(resumeId, userId)
                .stream()
                .findFirst()
                .map(ResumeVersion::getContentText)
                .orElse("");
    }

    @SuppressWarnings("unchecked")
    private List<RankedJob> extractRanked(JobDiscoveryRun run) {
        Object raw = run.getResultPayload().get("rankedJobs");
        if (!(raw instanceof List<?> list)) {
            return List.of();
        }
        List<RankedJob> ranked = new ArrayList<>();
        for (Object item : list) {
            if (item instanceof RankedJob rankedJob) {
                ranked.add(rankedJob);
            } else if (item instanceof Map<?, ?> map) {
                ranked.add(new RankedJob(
                        UUID.fromString(String.valueOf(map.get("jobId"))),
                        String.valueOf(map.get("title")),
                        map.get("company") == null ? null : String.valueOf(map.get("company")),
                        map.get("sourceUrl") == null ? null : String.valueOf(map.get("sourceUrl")),
                        ((Number) map.get("rankScore")).doubleValue(),
                        String.valueOf(map.get("recommendation")),
                        asStringList(map.get("matchedSkills")),
                        asStringList(map.get("missingSkills"))
                ));
            }
        }
        return ranked;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> extractPipeline(JobDiscoveryRun run) {
        Object raw = run.getResultPayload().get("pipeline");
        if (raw instanceof Map<?, ?> map) {
            return (Map<String, Object>) map;
        }
        return Map.of();
    }

    private static List<String> asStringList(Object value) {
        if (!(value instanceof List<?> list)) {
            return List.of();
        }
        List<String> out = new ArrayList<>();
        for (Object entry : list) {
            if (entry != null) {
                out.add(String.valueOf(entry));
            }
        }
        return out;
    }

    private DiscoveryRunResponse toResponse(JobDiscoveryRun run, List<RankedJob> ranked, Map<String, Object> pipeline) {
        return new DiscoveryRunResponse(
                run.getId(),
                run.getUserId(),
                run.getResumeId(),
                run.getStatus(),
                run.getSource(),
                run.getQuery(),
                run.getDiscoveredCount(),
                run.getMatchedCount(),
                ranked,
                run.getErrorMessage(),
                true,
                "User approval is mandatory before any application submission.",
                pipeline
        );
    }
}
