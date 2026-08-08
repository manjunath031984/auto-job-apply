package com.autojobapply.resume.service;

import com.autojobapply.common.config.AppProperties;
import com.autojobapply.common.exception.Exceptions;
import com.autojobapply.common.security.SecurityUtils;
import com.autojobapply.resume.domain.Resume;
import com.autojobapply.resume.domain.ResumeChunk;
import com.autojobapply.resume.domain.ResumeSection;
import com.autojobapply.resume.domain.ResumeVersion;
import com.autojobapply.resume.dto.ResumeDtos.CreateResumeChunkRequest;
import com.autojobapply.resume.dto.ResumeDtos.CreateResumeRequest;
import com.autojobapply.resume.dto.ResumeDtos.CreateResumeVersionRequest;
import com.autojobapply.resume.dto.ResumeDtos.ResumeChunkResponse;
import com.autojobapply.resume.dto.ResumeDtos.ResumeResponse;
import com.autojobapply.resume.dto.ResumeDtos.ResumeSectionResponse;
import com.autojobapply.resume.dto.ResumeDtos.ResumeVersionResponse;
import com.autojobapply.resume.dto.ResumeDtos.UpdateResumeRequest;
import com.autojobapply.resume.repository.ResumeChunkRepository;
import com.autojobapply.resume.repository.ResumeRepository;
import com.autojobapply.resume.repository.ResumeSectionRepository;
import com.autojobapply.resume.repository.ResumeVersionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class ResumeService {

    private static final Set<String> ALLOWED_STATUSES = Set.of("UPLOADED", "PROCESSING", "PARSED", "FAILED", "ARCHIVED");

    private final ResumeRepository resumeRepository;
    private final ResumeVersionRepository resumeVersionRepository;
    private final ResumeChunkRepository resumeChunkRepository;
    private final ResumeSectionRepository resumeSectionRepository;
    private final AppProperties appProperties;

    public ResumeService(
            ResumeRepository resumeRepository,
            ResumeVersionRepository resumeVersionRepository,
            ResumeChunkRepository resumeChunkRepository,
            ResumeSectionRepository resumeSectionRepository,
            AppProperties appProperties
    ) {
        this.resumeRepository = resumeRepository;
        this.resumeVersionRepository = resumeVersionRepository;
        this.resumeChunkRepository = resumeChunkRepository;
        this.resumeSectionRepository = resumeSectionRepository;
        this.appProperties = appProperties;
    }

    @Transactional(readOnly = true)
    public List<ResumeResponse> listMine() {
        UUID userId = SecurityUtils.currentUserId();
        return resumeRepository.findByUserIdOrderByCreatedAtDesc(userId).stream().map(this::toResume).toList();
    }

    @Transactional(readOnly = true)
    public ResumeResponse get(UUID resumeId) {
        return toResume(requireOwnedResume(resumeId));
    }

    @Transactional
    public ResumeResponse create(CreateResumeRequest request) {
        UUID userId = SecurityUtils.currentUserId();
        Resume resume = new Resume(userId, request.title().trim());
        resume.setStoragePath(request.storagePath());
        resume.setOriginalFilename(request.originalFilename());
        resume.setContentType(request.contentType());
        resume.setFileSizeBytes(request.fileSizeBytes());
        if (Boolean.TRUE.equals(request.primary())) {
            resumeRepository.clearPrimaryForUser(userId);
            resume.setPrimaryResume(true);
        }
        if (resume.getStoragePath() == null || resume.getStoragePath().isBlank()) {
            resume.setStoragePath(defaultStoragePath(userId, resume.getTitle()));
        }
        return toResume(resumeRepository.save(resume));
    }

    @Transactional
    public ResumeResponse update(UUID resumeId, UpdateResumeRequest request) {
        Resume resume = requireOwnedResume(resumeId);
        if (request.title() != null && !request.title().isBlank()) {
            resume.setTitle(request.title().trim());
        }
        if (request.status() != null) {
            if (!ALLOWED_STATUSES.contains(request.status())) {
                throw Exceptions.badRequest("Invalid resume status");
            }
            resume.setStatus(request.status());
        }
        if (Boolean.TRUE.equals(request.primary())) {
            resumeRepository.clearPrimaryForUser(resume.getUserId());
            resume.setPrimaryResume(true);
        } else if (Boolean.FALSE.equals(request.primary())) {
            resume.setPrimaryResume(false);
        }
        return toResume(resumeRepository.save(resume));
    }

    @Transactional
    public void delete(UUID resumeId) {
        Resume resume = requireOwnedResume(resumeId);
        resumeRepository.delete(resume);
    }

    @Transactional(readOnly = true)
    public List<ResumeVersionResponse> listVersions(UUID resumeId) {
        Resume resume = requireOwnedResume(resumeId);
        return resumeVersionRepository.findByResumeIdAndUserIdOrderByVersionNumberDesc(resume.getId(), resume.getUserId())
                .stream()
                .map(this::toVersion)
                .toList();
    }

    @Transactional(readOnly = true)
    public ResumeVersionResponse getVersion(UUID versionId) {
        return toVersion(requireOwnedVersion(versionId));
    }

    @Transactional
    public ResumeVersionResponse createVersion(UUID resumeId, CreateResumeVersionRequest request) {
        Resume resume = requireOwnedResume(resumeId);
        int next = resumeVersionRepository.findMaxVersionNumber(resume.getId()) + 1;
        ResumeVersion version = new ResumeVersion(resume.getId(), resume.getUserId(), next, request.contentText());
        version.setParsedJson(request.parsedJson());
        version.setStoragePath(request.storagePath());
        return toVersion(resumeVersionRepository.save(version));
    }

    @Transactional(readOnly = true)
    public List<ResumeChunkResponse> listChunks(UUID versionId) {
        ResumeVersion version = requireOwnedVersion(versionId);
        return resumeChunkRepository.findByResumeVersionIdAndUserIdOrderByChunkIndexAsc(version.getId(), version.getUserId())
                .stream()
                .map(this::toChunk)
                .toList();
    }

    @Transactional(readOnly = true)
    public ResumeChunkResponse getChunk(UUID chunkId) {
        return toChunk(requireOwnedChunk(chunkId));
    }

    @Transactional(readOnly = true)
    public List<ResumeSectionResponse> listSections(UUID versionId) {
        ResumeVersion version = requireOwnedVersion(versionId);
        return resumeSectionRepository.findByResumeVersionIdAndUserIdOrderBySortOrderAsc(version.getId(), version.getUserId())
                .stream()
                .map(this::toSection)
                .toList();
    }

    @Transactional
    public ResumeChunkResponse createChunk(UUID versionId, CreateResumeChunkRequest request) {
        ResumeVersion version = requireOwnedVersion(versionId);
        ResumeChunk chunk = new ResumeChunk(version.getId(), version.getUserId(), request.chunkIndex(), request.content());
        chunk.setMetadata(request.metadata());
        return toChunk(resumeChunkRepository.save(chunk));
    }

    private Resume requireOwnedResume(UUID resumeId) {
        Resume resume = resumeRepository.findById(resumeId)
                .orElseThrow(() -> Exceptions.notFound("Resume not found"));
        SecurityUtils.requireSelfOrAdmin(resume.getUserId());
        return resume;
    }

    private ResumeVersion requireOwnedVersion(UUID versionId) {
        ResumeVersion version = resumeVersionRepository.findById(versionId)
                .orElseThrow(() -> Exceptions.notFound("Resume version not found"));
        SecurityUtils.requireSelfOrAdmin(version.getUserId());
        return version;
    }

    private ResumeChunk requireOwnedChunk(UUID chunkId) {
        ResumeChunk chunk = resumeChunkRepository.findById(chunkId)
                .orElseThrow(() -> Exceptions.notFound("Resume chunk not found"));
        SecurityUtils.requireSelfOrAdmin(chunk.getUserId());
        return chunk;
    }

    private String defaultStoragePath(UUID userId, String title) {
        String bucket = appProperties.getSupabase().getStorageBucket();
        return bucket + "/" + userId + "/" + title.replaceAll("[^a-zA-Z0-9-_]", "_") + ".bin";
    }

    private ResumeResponse toResume(Resume resume) {
        return new ResumeResponse(
                resume.getId(),
                resume.getUserId(),
                resume.getTitle(),
                resume.getStoragePath(),
                resume.getOriginalFilename(),
                resume.getContentType(),
                resume.getFileSizeBytes(),
                resume.getStatus(),
                resume.isPrimaryResume(),
                resume.getFailureReason(),
                resume.getProcessingStartedAt(),
                resume.getProcessingCompletedAt()
        );
    }

    private ResumeVersionResponse toVersion(ResumeVersion version) {
        return new ResumeVersionResponse(
                version.getId(),
                version.getResumeId(),
                version.getUserId(),
                version.getVersionNumber(),
                version.getContentText(),
                version.getParsedJson(),
                version.getStoragePath()
        );
    }

    private ResumeChunkResponse toChunk(ResumeChunk chunk) {
        return new ResumeChunkResponse(
                chunk.getId(),
                chunk.getResumeVersionId(),
                chunk.getUserId(),
                chunk.getChunkIndex(),
                chunk.getContent(),
                chunk.getMetadata()
        );
    }

    private ResumeSectionResponse toSection(ResumeSection section) {
        return new ResumeSectionResponse(
                section.getId(),
                section.getResumeVersionId(),
                section.getUserId(),
                section.getSectionType(),
                section.getTitle(),
                section.getContent(),
                section.getSortOrder()
        );
    }
}
