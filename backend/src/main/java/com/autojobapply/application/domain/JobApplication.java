package com.autojobapply.application.domain;

import com.autojobapply.common.persistence.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "applications")
public class JobApplication extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "job_id", nullable = false)
    private UUID jobId;

    @Column(name = "resume_id")
    private UUID resumeId;

    @Column(name = "resume_version_id")
    private UUID resumeVersionId;

    @Column(name = "cover_letter_id")
    private UUID coverLetterId;

    @Column(name = "generated_resume_id")
    private UUID generatedResumeId;

    @Column(nullable = false, length = 32)
    private String status = "SAVED";

    @Column(name = "submitted_at")
    private Instant submittedAt;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(name = "idempotency_key", length = 120)
    private String idempotencyKey;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected JobApplication() {
    }

    public JobApplication(UUID userId, UUID jobId) {
        this.userId = userId;
        this.jobId = jobId;
        this.status = "SAVED";
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public UUID getJobId() {
        return jobId;
    }

    public UUID getResumeId() {
        return resumeId;
    }

    public void setResumeId(UUID resumeId) {
        this.resumeId = resumeId;
    }

    public UUID getResumeVersionId() {
        return resumeVersionId;
    }

    public void setResumeVersionId(UUID resumeVersionId) {
        this.resumeVersionId = resumeVersionId;
    }

    public UUID getCoverLetterId() {
        return coverLetterId;
    }

    public void setCoverLetterId(UUID coverLetterId) {
        this.coverLetterId = coverLetterId;
    }

    public UUID getGeneratedResumeId() {
        return generatedResumeId;
    }

    public void setGeneratedResumeId(UUID generatedResumeId) {
        this.generatedResumeId = generatedResumeId;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Instant getSubmittedAt() {
        return submittedAt;
    }

    public void setSubmittedAt(Instant submittedAt) {
        this.submittedAt = submittedAt;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public void setIdempotencyKey(String idempotencyKey) {
        this.idempotencyKey = idempotencyKey;
    }

    public long getVersion() {
        return version;
    }
}
