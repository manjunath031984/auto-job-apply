package com.autojobapply.resume.repository;

import com.autojobapply.resume.domain.ResumeVersion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ResumeVersionRepository extends JpaRepository<ResumeVersion, UUID> {
    List<ResumeVersion> findByResumeIdAndUserIdOrderByVersionNumberDesc(UUID resumeId, UUID userId);

    Optional<ResumeVersion> findByIdAndUserId(UUID id, UUID userId);

    @Query("select coalesce(max(v.versionNumber), 0) from ResumeVersion v where v.resumeId = :resumeId")
    int findMaxVersionNumber(@Param("resumeId") UUID resumeId);
}
