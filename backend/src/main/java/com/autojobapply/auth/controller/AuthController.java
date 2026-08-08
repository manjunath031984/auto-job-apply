package com.autojobapply.auth.controller;

import com.autojobapply.auth.model.AuthenticatedUser;
import com.autojobapply.common.security.SecurityUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    @GetMapping("/me")
    public MeResponse me() {
        AuthenticatedUser user = SecurityUtils.currentUser();
        return new MeResponse(user.id(), user.email(), user.role().name());
    }

    public record MeResponse(UUID id, String email, String role) {
    }
}
