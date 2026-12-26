package com.mahra.identity.application;

import com.mahra.identity.Role;
import com.mahra.identity.domain.RefreshTokenRepository;
import com.mahra.identity.domain.User;
import com.mahra.identity.domain.UserRepository;
import com.mahra.shared.audit.AuditLog;
import com.mahra.shared.exception.ErrorType;
import com.mahra.shared.exception.MahraException;
import java.time.Clock;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Administrative account operations. Callers pass the acting user's id and roles (from the API layer). */
@Service
public class UserAdminService {
    private static final Set<Role> PRIVILEGED = Set.of(Role.ADMIN, Role.SUPER_ADMIN);
    private static final Set<Role> MANAGED_BY_OTHER_MODULES = Set.of(Role.SELLER, Role.SELLER_STAFF);

    private final UserRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final AuditLog audit;
    private final Clock clock;

    UserAdminService(UserRepository users, RefreshTokenRepository refreshTokens, AuditLog audit, Clock clock) {
        this.users = users;
        this.refreshTokens = refreshTokens;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional
    public UserView setSuspended(UUID actorId, Set<String> actorRoles, UUID targetId, boolean suspended) {
        User target = guardedTarget(actorId, actorRoles, targetId);
        if (suspended) {
            target.suspend(clock.instant());
            refreshTokens.findByUserIdAndRevokedAtIsNull(targetId).forEach(t -> t.revoke(clock.instant()));
        } else {
            target.activate(clock.instant());
        }
        audit.record(actorId, suspended ? "USER_SUSPENDED" : "USER_ACTIVATED", "USER", targetId.toString(), null);
        return UserView.from(target);
    }

    @Transactional
    public UserView grantRole(UUID actorId, Set<String> actorRoles, UUID targetId, Role role) {
        checkRoleChange(actorRoles, role);
        User target = guardedTarget(actorId, actorRoles, targetId);
        target.grant(role, clock.instant());
        audit.record(actorId, "ROLE_GRANTED", "USER", targetId.toString(), Map.of("role", role.name()));
        return UserView.from(target);
    }

    @Transactional
    public UserView revokeRole(UUID actorId, Set<String> actorRoles, UUID targetId, Role role) {
        checkRoleChange(actorRoles, role);
        User target = guardedTarget(actorId, actorRoles, targetId);
        target.revoke(role, clock.instant());
        audit.record(actorId, "ROLE_REVOKED", "USER", targetId.toString(), Map.of("role", role.name()));
        return UserView.from(target);
    }

    private void checkRoleChange(Set<String> actorRoles, Role role) {
        if (MANAGED_BY_OTHER_MODULES.contains(role)) {
            throw new MahraException(ErrorType.UNPROCESSABLE, "ROLE_MANAGED_AUTOMATICALLY",
                    "This role is assigned automatically through seller registration and staff management.");
        }
        if (PRIVILEGED.contains(role) && !actorRoles.contains(Role.SUPER_ADMIN.name())) {
            throw new MahraException(ErrorType.FORBIDDEN, "FORBIDDEN",
                    "Only a super admin can change administrator roles.");
        }
    }

    /** Admins may not act on themselves or on other administrators unless they are SUPER_ADMIN. */
    private User guardedTarget(UUID actorId, Set<String> actorRoles, UUID targetId) {
        if (actorId.equals(targetId)) {
            throw new MahraException(ErrorType.UNPROCESSABLE, "SELF_MODIFICATION",
                    "You cannot change your own status or roles.");
        }
        User target = users.findById(targetId).orElseThrow(() ->
                new MahraException(ErrorType.NOT_FOUND, "USER_NOT_FOUND", "User not found."));
        boolean targetPrivileged = target.roles().stream().anyMatch(PRIVILEGED::contains);
        if (targetPrivileged && !actorRoles.contains(Role.SUPER_ADMIN.name())) {
            throw new MahraException(ErrorType.FORBIDDEN, "FORBIDDEN",
                    "Only a super admin can modify administrator accounts.");
        }
        return target;
    }
}
