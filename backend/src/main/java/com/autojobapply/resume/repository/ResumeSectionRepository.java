package com.autojobapply.resume.repository;

import com.autojobapply.resume.domain.ResumeSection;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ResumeSectionRepository extends JpaRepository<ResumeSection, UUID> {
    List<ResumeSection> findByResumeVersionIdAndUserIdOrderBySortOrderAsc(UUID resumeVersionId, UUID userId);

    void deleteByResumeVersionId(UUID resumeVersionId);
}
