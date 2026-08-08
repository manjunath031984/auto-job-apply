package com.autojobapply.job.service;

import com.autojobapply.common.cache.ResilientCacheService;
import com.autojobapply.common.exception.Exceptions;
import com.autojobapply.common.security.SecurityUtils;
import com.autojobapply.job.domain.Job;
import com.autojobapply.job.dto.JobDtos.CreateJobRequest;
import com.autojobapply.job.dto.JobDtos.JobPageResponse;
import com.autojobapply.job.dto.JobDtos.JobResponse;
import com.autojobapply.job.dto.JobDtos.UpdateJobRequest;
import com.autojobapply.job.repository.JobRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class JobService {

    private static final Set<String> EMPLOYMENT_TYPES = Set.of(
            "FULL_TIME", "PART_TIME", "CONTRACT", "INTERNSHIP", "TEMPORARY", "OTHER"
    );
    private static final Set<String> SORT_FIELDS = Set.of(
            "createdAt", "postedAt", "title", "company", "salaryMin", "salaryMax"
    );
    private static final Duration JOB_CACHE_TTL = Duration.ofMinutes(2);

    private final JobRepository jobRepository;
    private final ResilientCacheService cacheService;

    public JobService(JobRepository jobRepository, ResilientCacheService cacheService) {
        this.jobRepository = jobRepository;
        this.cacheService = cacheService;
    }

    @Transactional(readOnly = true)
    public JobPageResponse search(
            String title,
            String company,
            String location,
            String employmentType,
            String source,
            int page,
            int size,
            String sortBy,
            String sortDir
    ) {
        UUID userId = SecurityUtils.currentUserId();
        String sortField = sortBy == null || sortBy.isBlank() ? "createdAt" : sortBy;
        if (!SORT_FIELDS.contains(sortField)) {
            throw Exceptions.badRequest("Unsupported sort field");
        }
        Sort.Direction direction = "asc".equalsIgnoreCase(sortDir) ? Sort.Direction.ASC : Sort.Direction.DESC;
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), Sort.by(direction, sortField));
        Page<Job> result = jobRepository.searchMine(
                userId,
                blankToNull(title),
                blankToNull(company),
                blankToNull(location),
                blankToNull(employmentType),
                blankToNull(source),
                pageable
        );
        List<JobResponse> content = result.getContent().stream().map(this::toResponse).toList();
        return new JobPageResponse(content, result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
    }

    @Transactional(readOnly = true)
    public JobResponse get(UUID jobId) {
        UUID userId = SecurityUtils.currentUserId();
        String cacheKey = "job:" + userId + ":" + jobId;
        return cacheService.get(cacheKey, JobResponse.class).orElseGet(() -> {
            Job job = jobRepository.findById(jobId).orElseThrow(() -> Exceptions.notFound("Job not found"));
            if (job.getCreatedByUserId() != null) {
                SecurityUtils.requireSelfOrAdmin(job.getCreatedByUserId());
            }
            JobResponse response = toResponse(job);
            cacheService.put(cacheKey, response, JOB_CACHE_TTL);
            return response;
        });
    }

    @Transactional
    public JobResponse create(CreateJobRequest request) {
        UUID userId = SecurityUtils.currentUserId();
        validateEmploymentType(request.employmentType());
        validateSalary(request.salaryMin(), request.salaryMax());
        Job job = new Job(request.title().trim(), userId);
        applyCreate(job, request);
        JobResponse response = toResponse(jobRepository.save(job));
        cacheService.put("job:" + userId + ":" + response.id(), response, JOB_CACHE_TTL);
        return response;
    }

    @Transactional
    public JobResponse update(UUID jobId, UpdateJobRequest request) {
        Job job = jobRepository.findById(jobId).orElseThrow(() -> Exceptions.notFound("Job not found"));
        if (job.getCreatedByUserId() == null) {
            throw Exceptions.forbidden("System jobs cannot be updated by users");
        }
        SecurityUtils.requireSelfOrAdmin(job.getCreatedByUserId());
        if (request.employmentType() != null) {
            validateEmploymentType(request.employmentType());
        }
        validateSalary(
                request.salaryMin() != null ? request.salaryMin() : job.getSalaryMin(),
                request.salaryMax() != null ? request.salaryMax() : job.getSalaryMax()
        );
        applyUpdate(job, request);
        JobResponse response = toResponse(jobRepository.save(job));
        cacheService.evict("job:" + job.getCreatedByUserId() + ":" + jobId);
        cacheService.put("job:" + job.getCreatedByUserId() + ":" + jobId, response, JOB_CACHE_TTL);
        return response;
    }

    @Transactional
    public void delete(UUID jobId) {
        Job job = jobRepository.findById(jobId).orElseThrow(() -> Exceptions.notFound("Job not found"));
        if (job.getCreatedByUserId() == null) {
            throw Exceptions.forbidden("System jobs cannot be deleted by users");
        }
        SecurityUtils.requireSelfOrAdmin(job.getCreatedByUserId());
        jobRepository.delete(job);
        cacheService.evict("job:" + job.getCreatedByUserId() + ":" + jobId);
    }

    private void applyCreate(Job job, CreateJobRequest request) {
        job.setCompany(request.company());
        job.setLocation(request.location());
        job.setDescription(request.description());
        job.setSkills(request.skills());
        job.setExperienceYears(request.experienceYears());
        job.setExperienceText(request.experience());
        job.setSalaryMin(request.salaryMin());
        job.setSalaryMax(request.salaryMax());
        job.setSalaryCurrency(request.salaryCurrency());
        job.setEmploymentType(normalizeEmployment(request.employmentType()));
        if (request.source() != null && !request.source().isBlank()) {
            job.setSource(request.source().trim());
        }
        job.setSourceUrl(request.sourceUrl());
        job.setUrl(request.sourceUrl());
        job.setPostedAt(request.postedDate());
        job.setRawPayload(request.rawPayload());
    }

    private void applyUpdate(Job job, UpdateJobRequest request) {
        if (request.title() != null && !request.title().isBlank()) {
            job.setTitle(request.title().trim());
        }
        if (request.company() != null) {
            job.setCompany(request.company());
        }
        if (request.location() != null) {
            job.setLocation(request.location());
        }
        if (request.description() != null) {
            job.setDescription(request.description());
        }
        if (request.skills() != null) {
            job.setSkills(request.skills());
        }
        if (request.experienceYears() != null) {
            job.setExperienceYears(request.experienceYears());
        }
        if (request.experience() != null) {
            job.setExperienceText(request.experience());
        }
        if (request.salaryMin() != null) {
            job.setSalaryMin(request.salaryMin());
        }
        if (request.salaryMax() != null) {
            job.setSalaryMax(request.salaryMax());
        }
        if (request.salaryCurrency() != null) {
            job.setSalaryCurrency(request.salaryCurrency());
        }
        if (request.employmentType() != null) {
            job.setEmploymentType(normalizeEmployment(request.employmentType()));
        }
        if (request.source() != null && !request.source().isBlank()) {
            job.setSource(request.source().trim());
        }
        if (request.sourceUrl() != null) {
            job.setSourceUrl(request.sourceUrl());
            job.setUrl(request.sourceUrl());
        }
        if (request.postedDate() != null) {
            job.setPostedAt(request.postedDate());
        }
        if (request.rawPayload() != null) {
            job.setRawPayload(request.rawPayload());
        }
    }

    private void validateEmploymentType(String employmentType) {
        if (employmentType == null || employmentType.isBlank()) {
            return;
        }
        if (!EMPLOYMENT_TYPES.contains(employmentType.trim().toUpperCase(Locale.ROOT))) {
            throw Exceptions.badRequest("Invalid employmentType");
        }
    }

    private void validateSalary(java.math.BigDecimal min, java.math.BigDecimal max) {
        if (min != null && max != null && min.compareTo(max) > 0) {
            throw Exceptions.badRequest("salaryMin cannot exceed salaryMax");
        }
    }

    private String normalizeEmployment(String employmentType) {
        return employmentType == null || employmentType.isBlank()
                ? null
                : employmentType.trim().toUpperCase(Locale.ROOT);
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private JobResponse toResponse(Job job) {
        return new JobResponse(
                job.getId(),
                job.getExternalId(),
                job.getSource(),
                job.getTitle(),
                job.getCompany(),
                job.getLocation(),
                job.getDescription(),
                job.getSkills(),
                job.getExperienceYears(),
                job.getExperienceText(),
                job.getSalaryMin(),
                job.getSalaryMax(),
                job.getSalaryCurrency(),
                job.getEmploymentType(),
                job.getSourceUrl() != null ? job.getSourceUrl() : job.getUrl(),
                job.getPostedAt(),
                job.getCreatedByUserId()
        );
    }
}
