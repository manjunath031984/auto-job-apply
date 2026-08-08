package com.autojobapply.application.repository;

import com.autojobapply.application.domain.ApplicationAnswer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ApplicationAnswerRepository extends JpaRepository<ApplicationAnswer, UUID> {
    List<ApplicationAnswer> findByApplicationIdAndUserIdOrderByCreatedAtAsc(UUID applicationId, UUID userId);

    Optional<ApplicationAnswer> findByIdAndUserId(UUID id, UUID userId);
}
