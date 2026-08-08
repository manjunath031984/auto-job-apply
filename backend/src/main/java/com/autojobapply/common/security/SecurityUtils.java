package com.autojobapply.common.security;

import com.autojobapply.auth.model.AuthenticatedUser;
import com.autojobapply.auth.model.Role;
import com.autojobapply.common.exception.Exceptions;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.UUID;

public final class SecurityUtils {

    private SecurityUtils() {
    }

    public static AuthenticatedUser currentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthenticatedUser user)) {
            throw Exceptions.unauthorized("Authentication required");
        }
        return user;
    }

    public static UUID currentUserId() {
        return currentUser().id();
    }

    public static boolean isAdmin() {
        return currentUser().role() == Role.ADMIN;
    }

    public static void requireSelfOrAdmin(UUID resourceOwnerId) {
        AuthenticatedUser user = currentUser();
        if (user.role() != Role.ADMIN && !user.id().equals(resourceOwnerId)) {
            throw Exceptions.forbidden("You do not have access to this resource");
        }
    }
}
