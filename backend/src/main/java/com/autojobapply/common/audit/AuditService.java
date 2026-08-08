package com.autojobapply.common.audit;

import com.autojobapply.common.logging.CorrelationIdFilter;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.UUID;

@Service
public class AuditService {

    private final AuditLogRepository auditLogRepository;

    public AuditService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional
    public void record(UUID userId, String action, String resourceType, UUID resourceId, Map<String, Object> details) {
        auditLogRepository.save(new AuditLog(
                userId,
                action,
                resourceType,
                resourceId,
                MDC.get(CorrelationIdFilter.MDC_KEY),
                details
        ));
    }
}
