package com.nexus.auth.security;

import com.nexus.common.exception.UnauthorizedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.UUID;

/**
 * Convenience accessor for the currently authenticated user id.
 */
public final class SecurityUtils {

    private SecurityUtils() {}

    public static AuthenticatedUser current() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof AuthenticatedUser user)) {
            throw new UnauthorizedException("not authenticated");
        }
        return user;
    }

    public static UUID currentUserId() {
        return current().userId();
    }
}
