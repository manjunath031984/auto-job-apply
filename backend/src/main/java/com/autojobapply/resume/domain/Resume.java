package com.autojobapply.resume.domain;

import com.autojobapply.common.persistence.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;

@Entity
@Table(name = "resumes")
public class Resume extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(name = "storage_path", length = 1000)
    private String storagePath;

    @Column(name = "original_filename", length = 500)
    private String originalFilename;

    @Column(name = "content_type", length = 200)
    private String contentType;

    @Column(name = "file_size_bytes")
    private Long fileSizeBytes;

    @Column(nullable = false, length = 32)
    private String status = "UPLOADED";

    @Column(name = "is_primary", nullable = false)
    private boolean primaryResume;

    @Column(name = "failure_reason", columnDefinition = "TEXT")
    private String failureReason;

    @Column(name = "processing_started_at")
    private java.time.Instant processingStartedAt;

    @Column(name = "processing_completed_at")
    private java.time.Instant processingCompletedAt;

    protected Resume() {
    }

    public Resume(UUID userId, String title) {
        this.userId = userId;
        this.title = title;
        this.status = "UPLOADED";
        this.primaryResume = false;
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getStoragePath() {
        return storagePath;
    }

    public void setStoragePath(String storagePath) {
        this.storagePath = storagePath;
    }

    public String getOriginalFilename() {
        return originalFilename;
    }

    public void setOriginalFilename(String originalFilename) {
        this.originalFilename = originalFilename;
    }

    public String getContentType() {
        return contentType;
    }

    public void setContentType(String contentType) {
        this.contentType = contentType;
    }

    public Long getFileSizeBytes() {
        return fileSizeBytes;
    }

    public void setFileSizeBytes(Long fileSizeBytes) {
        this.fileSizeBytes = fileSizeBytes;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public boolean isPrimaryResume() {
        return primaryResume;
    }

    public void setPrimaryResume(boolean primaryResume) {
        this.primaryResume = primaryResume;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public void setFailureReason(String failureReason) {
        this.failureReason = failureReason;
    }

    public java.time.Instant getProcessingStartedAt() {
        return processingStartedAt;
    }

    public void setProcessingStartedAt(java.time.Instant processingStartedAt) {
        this.processingStartedAt = processingStartedAt;
    }

    public java.time.Instant getProcessingCompletedAt() {
        return processingCompletedAt;
    }

    public void setProcessingCompletedAt(java.time.Instant processingCompletedAt) {
        this.processingCompletedAt = processingCompletedAt;
    }
}
