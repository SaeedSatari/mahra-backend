package com.mahra.identity.api;

import com.mahra.identity.application.AccountService;
import com.mahra.identity.application.AuthService;
import com.mahra.identity.application.SessionView;
import com.mahra.identity.application.UserView;
import com.mahra.identity.domain.CodeChannel;
import com.mahra.shared.security.CurrentUser;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users/me")
@Tag(name = "Current user")
class UserController {
    private final AccountService accounts;
    private final AuthService auth;

    UserController(AccountService accounts, AuthService auth) {
        this.accounts = accounts;
        this.auth = auth;
    }

    record UpdateProfileRequest(@NotBlank @Size(max = 200) String fullName) {}

    record VerificationRequest(@NotNull CodeChannel channel) {}

    record VerificationConfirmRequest(@NotNull CodeChannel channel, @NotBlank @Size(max = 12) String code) {}

    @GetMapping
    UserView me() {
        return accounts.profile(CurrentUser.id());
    }

    @PatchMapping
    UserView update(@Valid @RequestBody UpdateProfileRequest r) {
        return accounts.rename(CurrentUser.id(), r.fullName());
    }

    @PostMapping("/verification/request")
    @ResponseStatus(HttpStatus.ACCEPTED)
    void requestVerification(@Valid @RequestBody VerificationRequest r) {
        accounts.requestVerification(CurrentUser.id(), r.channel());
    }

    @PostMapping("/verification/confirm")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void confirmVerification(@Valid @RequestBody VerificationConfirmRequest r) {
        accounts.confirmVerification(CurrentUser.id(), r.channel(), r.code());
    }

    @GetMapping("/sessions")
    List<SessionView> sessions() {
        return auth.sessions(CurrentUser.id());
    }

    @DeleteMapping("/sessions/{sessionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void revokeSession(@PathVariable UUID sessionId) {
        auth.revokeSession(CurrentUser.id(), sessionId);
    }
}
