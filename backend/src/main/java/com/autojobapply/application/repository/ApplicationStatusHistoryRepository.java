package com.autojobapply.application.repository;

import com.autojobapply.application.domain.ApplicationStatusHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ApplicationStatusHistoryRepository extends JpaRepository<ApplicationStatusHistory, UUID> {
    List<ApplicationStatusHistory> findByApplicationIdAndUserIdOrderByCreatedAtAsc(UUID applicationId, UUID userId);
}
