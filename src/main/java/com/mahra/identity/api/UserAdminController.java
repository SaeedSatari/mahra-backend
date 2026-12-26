package com.mahra.identity.api;

import com.mahra.identity.Role;
import com.mahra.identity.application.UserAdminService;
import com.mahra.identity.application.UserView;
import com.mahra.shared.security.CurrentUser;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Access is restricted to ADMIN / SUPER_ADMIN in SecurityConfig; the service enforces finer rules. */
@RestController
@RequestMapping("/api/v1/admin/users")
@Tag(name = "Administration")
class UserAdminController {
    private final UserAdminService admin;

    UserAdminController(UserAdminService admin) {
        this.admin = admin;
    }

    enum AccountStatus { ACTIVE, SUSPENDED }

    record StatusRequest(@NotNull AccountStatus status) {}

    @PutMapping("/{userId}/status")
    UserView setStatus(@PathVariable UUID userId, @Valid @RequestBody StatusRequest r) {
        return admin.setSuspended(CurrentUser.id(), CurrentUser.roles(), userId, r.status() == AccountStatus.SUSPENDED);
    }

    @PutMapping("/{userId}/roles/{role}")
    UserView grant(@PathVariable UUID userId, @PathVariable Role role) {
        return admin.grantRole(CurrentUser.id(), CurrentUser.roles(), userId, role);
    }

    @DeleteMapping("/{userId}/roles/{role}")
    UserView revoke(@PathVariable UUID userId, @PathVariable Role role) {
        return admin.revokeRole(CurrentUser.id(), CurrentUser.roles(), userId, role);
    }
}
