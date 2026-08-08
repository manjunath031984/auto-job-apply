package com.autojobapply.notification.service;

import com.autojobapply.common.audit.AuditService;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.UUID;

/**
 * Records user-visible workflow notifications via the audit trail.
 * Delivery channels (email/push) can be plugged in without changing callers.
 */
@Service
public class NotificationService {

    private final AuditService auditService;

    public NotificationService(AuditService auditService) {
        this.auditService = auditService;
    }

    public void notifyUser(UUID userId, String eventType, String message, Map<String, Object> details) {
        Map<String, Object> payload = details == null ? Map.of() : details;
        auditService.record(userId, "NOTIFICATION_" + eventType, "notification", userId, Map.of(
                "message", message == null ? "" : message,
                "details", payload
        ));
    }
}
