package com.mahra.shared.security;

import com.mahra.shared.exception.ErrorType;
import com.mahra.shared.exception.MahraException;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

/** Accessor for the authenticated caller. Call from the API layer and pass values inward. */
public final class CurrentUser {
    private CurrentUser() {}

    public static UUID id() {
        return UUID.fromString(jwt().getSubject());
    }

    public static Set<String> roles() {
        List<String> roles = jwt().getClaimAsStringList("roles");
        return roles == null ? Set.of() : Set.copyOf(roles);
    }

    /** Empty for anonymous callers (endpoints that allow both). */
    public static Optional<UUID> optionalId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof Jwt jwt) {
            return Optional.of(UUID.fromString(jwt.getSubject()));
        }
        return Optional.empty();
    }

    public static Set<String> optionalRoles() {
        return optionalId().isPresent() ? roles() : Set.of();
    }

    private static Jwt jwt() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof Jwt jwt) {
            return jwt;
        }
        throw new MahraException(ErrorType.UNAUTHORIZED, "UNAUTHORIZED", "Authentication is required.");
    }
}
