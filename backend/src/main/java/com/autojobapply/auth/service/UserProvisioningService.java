package com.autojobapply.auth.service;

import com.autojobapply.auth.config.SecurityConfig;
import com.autojobapply.auth.model.AuthenticatedUser;
import com.autojobapply.auth.model.Role;
import com.autojobapply.common.config.AppProperties;
import com.autojobapply.user.domain.Profile;
import com.autojobapply.user.domain.UserAccount;
import com.autojobapply.user.repository.ProfileRepository;
import com.autojobapply.user.repository.UserAccountRepository;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class UserProvisioningService {

    private final UserAccountRepository userAccountRepository;
    private final ProfileRepository profileRepository;
    private final AppProperties appProperties;

    public UserProvisioningService(
            UserAccountRepository userAccountRepository,
            ProfileRepository profileRepository,
            AppProperties appProperties
    ) {
        this.userAccountRepository = userAccountRepository;
        this.profileRepository = profileRepository;
        this.appProperties = appProperties;
    }

    @Transactional
    public AuthenticatedUser provisionFromJwt(Jwt jwt) {
        UUID userId = SecurityConfig.requireSubject(jwt);
        String email = resolveEmail(jwt);
        Role role = SecurityConfig.resolveRole(jwt, appProperties.getAuth().getAdminEmails(), email);

        UserAccount account = userAccountRepository.findById(userId)
                .or(() -> userAccountRepository.findByEmailIgnoreCase(email))
                .orElseGet(() -> userAccountRepository.save(new UserAccount(userId, email, role)));

        if (!account.getId().equals(userId)) {
            // Identity subject is authoritative; email collision with a different subject is rejected.
            throw new IllegalStateException("Authenticated subject does not match existing account for email");
        }

        if (email != null && !email.equalsIgnoreCase(account.getEmail())) {
            account.setEmail(email);
        }
        if (account.getRole() != role) {
            account.setRole(role);
        }
        userAccountRepository.save(account);

        if (!profileRepository.existsByUserId(userId)) {
            profileRepository.save(new Profile(userId));
        }

        return new AuthenticatedUser(account.getId(), account.getEmail(), account.getRole());
    }

    private String resolveEmail(Jwt jwt) {
        String email = jwt.getClaimAsString("email");
        if (email != null && !email.isBlank()) {
            return email.trim().toLowerCase();
        }
        return userIdFallbackEmail(jwt.getSubject());
    }

    private String userIdFallbackEmail(String subject) {
        return subject + "@users.local";
    }
}
