package com.autojobapply.resume.repository;

import com.autojobapply.resume.domain.Resume;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ResumeRepository extends JpaRepository<Resume, UUID> {
    List<Resume> findByUserIdOrderByCreatedAtDesc(UUID userId);

    Optional<Resume> findByIdAndUserId(UUID id, UUID userId);

    @Modifying
    @Query("update Resume r set r.primaryResume = false where r.userId = :userId and r.primaryResume = true")
    void clearPrimaryForUser(@Param("userId") UUID userId);
}
