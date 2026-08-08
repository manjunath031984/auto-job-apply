package com.autojobapply.user.controller;

import com.autojobapply.user.domain.UserAccount;
import com.autojobapply.user.repository.UserAccountRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final UserAccountRepository userAccountRepository;

    public AdminController(UserAccountRepository userAccountRepository) {
        this.userAccountRepository = userAccountRepository;
    }

    @GetMapping("/users")
    public List<AdminUserResponse> listUsers() {
        return userAccountRepository.findAll().stream()
                .map(u -> new AdminUserResponse(u.getId(), u.getEmail(), u.getRole().name(), u.getStatus()))
                .toList();
    }

    public record AdminUserResponse(UUID id, String email, String role, String status) {
    }
}
