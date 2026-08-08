package com.autojobapply.ai.prompt;

import com.autojobapply.common.exception.Exceptions;
import com.autojobapply.common.persistence.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;

@Entity
@Table(name = "prompt_templates")
public class PromptTemplate extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false)
    private int version;

    @Column(nullable = false, length = 64)
    private String purpose;

    @Column(name = "system_prompt", nullable = false, columnDefinition = "TEXT")
    private String systemPrompt;

    @Column(name = "user_prompt", nullable = false, columnDefinition = "TEXT")
    private String userPrompt;

    @Column(nullable = false)
    private boolean active = true;

    protected PromptTemplate() {
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public int getVersion() {
        return version;
    }

    public String getPurpose() {
        return purpose;
    }

    public String getSystemPrompt() {
        return systemPrompt;
    }

    public String getUserPrompt() {
        return userPrompt;
    }

    public boolean isActive() {
        return active;
    }

    public String renderUserPrompt(java.util.Map<String, String> values) {
        String rendered = userPrompt;
        for (var entry : values.entrySet()) {
            rendered = rendered.replace("{{" + entry.getKey() + "}}", entry.getValue() == null ? "" : entry.getValue());
        }
        if (rendered.contains("{{")) {
            throw Exceptions.badRequest("Prompt template missing required variables");
        }
        return rendered;
    }
}
