package com.autojobapply.application.repository;

import com.autojobapply.application.domain.GeneratedResume;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GeneratedResumeRepository extends JpaRepository<GeneratedResume, UUID> {
    List<GeneratedResume> findByUserIdOrderByCreatedAtDesc(UUID userId);

    Optional<GeneratedResume> findByIdAndUserId(UUID id, UUID userId);
}
