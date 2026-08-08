package com.autojobapply.user.dto;

import jakarta.validation.constraints.Size;

import java.util.Map;
import java.util.UUID;

public final class ProfileDtos {

    private ProfileDtos() {
    }

    public record ProfileResponse(
            UUID id,
            UUID userId,
            String fullName,
            String phone,
            String location,
            String headline,
            String summary,
            String linkedinUrl,
            String githubUrl,
            String portfolioUrl,
            Map<String, Object> preferences
    ) {
    }

    public record UpdateProfileRequest(
            @Size(max = 200) String fullName,
            @Size(max = 50) String phone,
            @Size(max = 200) String location,
            @Size(max = 300) String headline,
            @Size(max = 10000) String summary,
            @Size(max = 500) String linkedinUrl,
            @Size(max = 500) String githubUrl,
            @Size(max = 500) String portfolioUrl,
            Map<String, Object> preferences
    ) {
    }
}
