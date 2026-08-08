package com.autojobapply.discovery.repository;

import com.autojobapply.discovery.domain.JobDiscoveryRun;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface JobDiscoveryRunRepository extends JpaRepository<JobDiscoveryRun, UUID> {
    List<JobDiscoveryRun> findByUserIdOrderByCreatedAtDesc(UUID userId);

    Optional<JobDiscoveryRun> findByIdAndUserId(UUID id, UUID userId);
}
