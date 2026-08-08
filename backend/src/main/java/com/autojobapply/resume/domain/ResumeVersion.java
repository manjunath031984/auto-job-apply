package com.autojobapply.resume.domain;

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
@Table(name = "resume_versions")
public class ResumeVersion extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "resume_id", nullable = false)
    private UUID resumeId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "version_number", nullable = false)
    private int versionNumber;

    @Column(name = "content_text", columnDefinition = "TEXT")
    private String contentText;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "parsed_json", nullable = false, columnDefinition = "jsonb")
    private Map<String, Object> parsedJson = new HashMap<>();

    @Column(name = "storage_path", length = 1000)
    private String storagePath;

    protected ResumeVersion() {
    }

    public ResumeVersion(UUID resumeId, UUID userId, int versionNumber, String contentText) {
        this.resumeId = resumeId;
        this.userId = userId;
        this.versionNumber = versionNumber;
        this.contentText = contentText;
    }

    public UUID getId() {
        return id;
    }

    public UUID getResumeId() {
        return resumeId;
    }

    public UUID getUserId() {
        return userId;
    }

    public int getVersionNumber() {
        return versionNumber;
    }

    public String getContentText() {
        return contentText;
    }

    public void setContentText(String contentText) {
        this.contentText = contentText;
    }

    public Map<String, Object> getParsedJson() {
        return parsedJson;
    }

    public void setParsedJson(Map<String, Object> parsedJson) {
        this.parsedJson = parsedJson == null ? new HashMap<>() : parsedJson;
    }

    public String getStoragePath() {
        return storagePath;
    }

    public void setStoragePath(String storagePath) {
        this.storagePath = storagePath;
    }
}
