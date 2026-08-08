package com.autojobapply.job.repository;

import com.autojobapply.job.domain.Job;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface JobRepository extends JpaRepository<Job, UUID> {

    Optional<Job> findByIdAndCreatedByUserId(UUID id, UUID createdByUserId);

    Optional<Job> findByCreatedByUserIdAndSourceAndExternalId(UUID createdByUserId, String source, String externalId);

    @Query("""
            SELECT j FROM Job j
            WHERE j.createdByUserId = :userId
              AND (:title IS NULL OR LOWER(j.title) LIKE LOWER(CONCAT('%', CAST(:title AS string), '%')))
              AND (:company IS NULL OR LOWER(j.company) LIKE LOWER(CONCAT('%', CAST(:company AS string), '%')))
              AND (:location IS NULL OR LOWER(j.location) LIKE LOWER(CONCAT('%', CAST(:location AS string), '%')))
              AND (:employmentType IS NULL OR j.employmentType = :employmentType)
              AND (:source IS NULL OR j.source = :source)
            """)
    Page<Job> searchMine(
            @Param("userId") UUID userId,
            @Param("title") String title,
            @Param("company") String company,
            @Param("location") String location,
            @Param("employmentType") String employmentType,
            @Param("source") String source,
            Pageable pageable
    );
}
