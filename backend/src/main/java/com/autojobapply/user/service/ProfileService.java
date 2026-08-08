package com.autojobapply.user.service;

import com.autojobapply.common.exception.Exceptions;
import com.autojobapply.common.security.SecurityUtils;
import com.autojobapply.user.domain.Profile;
import com.autojobapply.user.dto.ProfileDtos.ProfileResponse;
import com.autojobapply.user.dto.ProfileDtos.UpdateProfileRequest;
import com.autojobapply.user.repository.ProfileRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class ProfileService {

    private final ProfileRepository profileRepository;

    public ProfileService(ProfileRepository profileRepository) {
        this.profileRepository = profileRepository;
    }

    @Transactional(readOnly = true)
    public ProfileResponse getMyProfile() {
        UUID userId = SecurityUtils.currentUserId();
        return toResponse(requireByUserId(userId));
    }

    @Transactional(readOnly = true)
    public ProfileResponse getById(UUID profileId) {
        Profile profile = profileRepository.findById(profileId)
                .orElseThrow(() -> Exceptions.notFound("Profile not found"));
        SecurityUtils.requireSelfOrAdmin(profile.getUserId());
        return toResponse(profile);
    }

    @Transactional
    public ProfileResponse updateMyProfile(UpdateProfileRequest request) {
        UUID userId = SecurityUtils.currentUserId();
        Profile profile = requireByUserId(userId);
        apply(profile, request);
        return toResponse(profileRepository.save(profile));
    }

    private Profile requireByUserId(UUID userId) {
        return profileRepository.findByUserId(userId)
                .orElseThrow(() -> Exceptions.notFound("Profile not found"));
    }

    private void apply(Profile profile, UpdateProfileRequest request) {
        if (request.fullName() != null) {
            profile.setFullName(request.fullName());
        }
        if (request.phone() != null) {
            profile.setPhone(request.phone());
        }
        if (request.location() != null) {
            profile.setLocation(request.location());
        }
        if (request.headline() != null) {
            profile.setHeadline(request.headline());
        }
        if (request.summary() != null) {
            profile.setSummary(request.summary());
        }
        if (request.linkedinUrl() != null) {
            profile.setLinkedinUrl(request.linkedinUrl());
        }
        if (request.githubUrl() != null) {
            profile.setGithubUrl(request.githubUrl());
        }
        if (request.portfolioUrl() != null) {
            profile.setPortfolioUrl(request.portfolioUrl());
        }
        if (request.preferences() != null) {
            profile.setPreferences(request.preferences());
        }
    }

    private ProfileResponse toResponse(Profile profile) {
        return new ProfileResponse(
                profile.getId(),
                profile.getUserId(),
                profile.getFullName(),
                profile.getPhone(),
                profile.getLocation(),
                profile.getHeadline(),
                profile.getSummary(),
                profile.getLinkedinUrl(),
                profile.getGithubUrl(),
                profile.getPortfolioUrl(),
                profile.getPreferences()
        );
    }
}
