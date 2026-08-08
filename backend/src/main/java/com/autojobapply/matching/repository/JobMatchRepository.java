package com.autojobapply.matching.repository;

import com.autojobapply.matching.domain.JobMatch;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface JobMatchRepository extends JpaRepository<JobMatch, UUID> {
    List<JobMatch> findByUserIdOrderByCreatedAtDesc(UUID userId);

    Optional<JobMatch> findByIdAndUserId(UUID id, UUID userId);
}
