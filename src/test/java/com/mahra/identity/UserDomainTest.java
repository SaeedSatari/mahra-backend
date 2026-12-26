package com.mahra.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.mahra.identity.domain.RefreshToken;
import com.mahra.identity.domain.User;
import com.mahra.shared.exception.MahraException;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class UserDomainTest {
    private static final Instant NOW = Instant.parse("2026-12-26T10:00:00Z");

    @Test
    void newUsersAreActiveCustomers() {
        User u = User.register("a@example.com", null, "hash", "Ada", NOW);
        assertThat(u.isActive()).isTrue();
        assertThat(u.roles()).containsExactly(Role.CUSTOMER);
    }

    @Test
    void aUserNeedsAtLeastOneContact() {
        assertThatThrownBy(() -> User.register(null, null, "hash", "Ada", NOW)).isInstanceOf(MahraException.class);
    }

    @Test
    void suspendAndActivateToggleStatus() {
        User u = User.register("a@example.com", null, "hash", "Ada", NOW);
        u.suspend(NOW);
        assertThat(u.isActive()).isFalse();
        u.activate(NOW);
        assertThat(u.isActive()).isTrue();
    }

    @Test
    void rolesCanBeGrantedAndRevoked() {
        User u = User.register("a@example.com", null, "hash", "Ada", NOW);
        u.grant(Role.EXPERT, NOW);
        assertThat(u.hasRole(Role.EXPERT)).isTrue();
        u.revoke(Role.EXPERT, NOW);
        assertThat(u.hasRole(Role.EXPERT)).isFalse();
    }

    @Test
    void refreshTokenLifecycle() {
        RefreshToken t = RefreshToken.issue(UUID.randomUUID(), UUID.randomUUID(), "h", NOW, NOW.plusSeconds(60));
        assertThat(t.isRevoked()).isFalse();
        assertThat(t.isExpired(NOW)).isFalse();
        assertThat(t.isExpired(NOW.plusSeconds(60))).isTrue();
        t.rotate(UUID.randomUUID(), NOW);
        assertThat(t.isRevoked()).isTrue();
    }
}
