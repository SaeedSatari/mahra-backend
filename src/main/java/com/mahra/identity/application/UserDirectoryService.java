package com.mahra.identity.application;

import com.mahra.identity.Role;
import com.mahra.identity.UserDirectory;
import com.mahra.identity.UserSummary;
import com.mahra.identity.domain.ContactNormalizer;
import com.mahra.identity.domain.User;
import com.mahra.identity.domain.UserRepository;
import com.mahra.shared.exception.ErrorType;
import com.mahra.shared.exception.MahraException;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class UserDirectoryService implements UserDirectory {
    private final UserRepository users;
    private final Clock clock;

    UserDirectoryService(UserRepository users, Clock clock) {
        this.users = users;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UserSummary> findById(UUID userId) {
        return users.findById(userId).map(UserDirectoryService::summary);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UserSummary> findByEmail(String email) {
        try {
            return users.findByEmail(ContactNormalizer.email(email)).map(UserDirectoryService::summary);
        } catch (MahraException e) {
            return Optional.empty();
        }
    }

    @Override
    @Transactional
    public void grantRole(UUID userId, Role role) {
        load(userId).grant(role, clock.instant());
    }

    @Override
    @Transactional
    public void revokeRole(UUID userId, Role role) {
        load(userId).revoke(role, clock.instant());
    }

    private User load(UUID userId) {
        return users.findById(userId).orElseThrow(() ->
                new MahraException(ErrorType.NOT_FOUND, "USER_NOT_FOUND", "User not found."));
    }

    private static UserSummary summary(User u) {
        return new UserSummary(u.id(), u.email(), u.fullName(), u.isActive());
    }
}
