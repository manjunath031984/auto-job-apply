package com.autojobapply.application.repository;

import com.autojobapply.application.domain.JobApplication;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface JobApplicationRepository extends JpaRepository<JobApplication, UUID> {
    List<JobApplication> findByUserIdOrderByCreatedAtDesc(UUID userId);

    Optional<JobApplication> findByIdAndUserId(UUID id, UUID userId);

    Optional<JobApplication> findByUserIdAndIdempotencyKey(UUID userId, String idempotencyKey);

    @Query("""
            select a from JobApplication a
            where a.userId = :userId
              and a.jobId = :jobId
              and a.status not in ('WITHDRAWN', 'REJECTED')
            """)
    Optional<JobApplication> findActiveByUserIdAndJobId(@Param("userId") UUID userId, @Param("jobId") UUID jobId);
}
