package com.autojobapply.resume.repository;

import com.autojobapply.resume.domain.ResumeChunk;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ResumeChunkRepository extends JpaRepository<ResumeChunk, UUID> {
    List<ResumeChunk> findByResumeVersionIdAndUserIdOrderByChunkIndexAsc(UUID resumeVersionId, UUID userId);

    Optional<ResumeChunk> findByIdAndUserId(UUID id, UUID userId);
}
