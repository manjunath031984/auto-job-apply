package com.autojobapply.discovery.domain;

import com.autojobapply.common.persistence.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "job_discovery_runs")
public class JobDiscoveryRun extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "resume_id")
    private UUID resumeId;

    @Column(nullable = false, length = 32)
    private String status = "DISCOVER";

    @Column(nullable = false, length = 100)
    private String source = "PERMITTED_FEED";

    @Column(length = 500)
    private String query;

    @Column(name = "discovered_count", nullable = false)
    private int discoveredCount;

    @Column(name = "matched_count", nullable = false)
    private int matchedCount;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "result_payload", nullable = false, columnDefinition = "jsonb")
    private Map<String, Object> resultPayload = new HashMap<>();

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    protected JobDiscoveryRun() {
    }

    public JobDiscoveryRun(UUID userId, UUID resumeId, String query, String source) {
        this.userId = userId;
        this.resumeId = resumeId;
        this.query = query;
        this.source = source == null ? "PERMITTED_FEED" : source;
        this.status = "DISCOVER";
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public UUID getResumeId() {
        return resumeId;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getSource() {
        return source;
    }

    public String getQuery() {
        return query;
    }

    public int getDiscoveredCount() {
        return discoveredCount;
    }

    public void setDiscoveredCount(int discoveredCount) {
        this.discoveredCount = discoveredCount;
    }

    public int getMatchedCount() {
        return matchedCount;
    }

    public void setMatchedCount(int matchedCount) {
        this.matchedCount = matchedCount;
    }

    public Map<String, Object> getResultPayload() {
        return resultPayload;
    }

    public void setResultPayload(Map<String, Object> resultPayload) {
        this.resultPayload = resultPayload == null ? new HashMap<>() : resultPayload;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }
}
