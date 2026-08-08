package com.autojobapply.user.controller;

import com.autojobapply.user.dto.ProfileDtos.ProfileResponse;
import com.autojobapply.user.dto.ProfileDtos.UpdateProfileRequest;
import com.autojobapply.user.service.ProfileService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/profiles")
public class ProfileController {

    private final ProfileService profileService;

    public ProfileController(ProfileService profileService) {
        this.profileService = profileService;
    }

    @GetMapping("/me")
    public ProfileResponse me() {
        return profileService.getMyProfile();
    }

    @PutMapping("/me")
    @ResponseStatus(HttpStatus.OK)
    public ProfileResponse updateMe(@Valid @RequestBody UpdateProfileRequest request) {
        return profileService.updateMyProfile(request);
    }

    @GetMapping("/{profileId}")
    public ProfileResponse getById(@PathVariable UUID profileId) {
        return profileService.getById(profileId);
    }
}
