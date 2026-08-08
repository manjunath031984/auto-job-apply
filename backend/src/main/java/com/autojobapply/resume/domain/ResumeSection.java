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
@Table(name = "resume_sections")
public class ResumeSection extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "resume_version_id", nullable = false)
    private UUID resumeVersionId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "section_type", nullable = false, length = 64)
    private String sectionType;

    @Column(length = 300)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    protected ResumeSection() {
    }

    public ResumeSection(UUID resumeVersionId, UUID userId, String sectionType, String title, String content, int sortOrder) {
        this.resumeVersionId = resumeVersionId;
        this.userId = userId;
        this.sectionType = sectionType;
        this.title = title;
        this.content = content;
        this.sortOrder = sortOrder;
    }

    public UUID getId() {
        return id;
    }

    public UUID getResumeVersionId() {
        return resumeVersionId;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getSectionType() {
        return sectionType;
    }

    public String getTitle() {
        return title;
    }

    public String getContent() {
        return content;
    }

    public int getSortOrder() {
        return sortOrder;
    }
}
