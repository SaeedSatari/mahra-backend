package com.mahra.identity.application;

import com.mahra.identity.Role;
import com.mahra.identity.domain.User;
import java.util.List;
import java.util.UUID;

public record UserView(UUID id, String email, String phone, String fullName, String status, List<Role> roles,
                       boolean emailVerified, boolean phoneVerified) {
    static UserView from(User u) {
        return new UserView(u.id(), u.email(), u.phone(), u.fullName(), u.status().name(),
                u.roles().stream().sorted().toList(), u.emailVerified(), u.phoneVerified());
    }
}
