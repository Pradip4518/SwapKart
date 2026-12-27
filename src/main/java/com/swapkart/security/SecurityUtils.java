package com.swapkart.security;

import com.swapkart.enums.Role;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

public final class SecurityUtils {

    private SecurityUtils() {
    }

    public static Optional<CustomUserDetails> getCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            return Optional.empty();
        }
        Object principal = auth.getPrincipal();
        if (principal instanceof CustomUserDetails userDetails) {
            return Optional.of(userDetails);
        }
        return Optional.empty();
    }

    public static Long getCurrentUserIdOrNull() {
        return getCurrentUser().map(CustomUserDetails::getId).orElse(null);
    }

    public static Long requireCurrentUserId() {
        return getCurrentUser()
                .map(CustomUserDetails::getId)
                .orElseThrow(() -> new IllegalStateException("Authenticated user required"));
    }

    public static boolean isAdmin() {
        return getCurrentUser()
                .map(u -> u.getRole() == Role.ADMIN)
                .orElse(false);
    }
}
