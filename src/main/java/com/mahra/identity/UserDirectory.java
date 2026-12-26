package com.mahra.identity;

import java.util.Optional;
import java.util.UUID;

/** The only way other modules interact with users. Implemented inside the identity module. */
public interface UserDirectory {
    Optional<UserSummary> findById(UUID userId);

    Optional<UserSummary> findByEmail(String email);

    void grantRole(UUID userId, Role role);

    void revokeRole(UUID userId, Role role);
}
