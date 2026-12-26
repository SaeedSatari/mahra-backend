package com.mahra.identity.api;

import com.mahra.identity.application.AccountService;
import com.mahra.identity.application.AuthService;
import com.mahra.identity.application.TokenPair;
import com.mahra.identity.application.UserView;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Authentication")
class AuthController {
    private final AuthService auth;
    private final AccountService accounts;

    AuthController(AuthService auth, AccountService accounts) {
        this.auth = auth;
        this.accounts = accounts;
    }

    record RegisterRequest(@Size(max = 254) String email, @Size(max = 32) String phone,
                           @NotBlank @Size(max = 128) String password,
                           @NotBlank @Size(max = 200) String fullName) {}

    record LoginRequest(@NotBlank @Size(max = 254) String identifier, @NotBlank @Size(max = 128) String password) {}

    record RefreshRequest(@NotBlank @Size(max = 200) String refreshToken) {}

    record ResetRequest(@NotBlank @Size(max = 254) String identifier) {}

    record ResetConfirmRequest(@NotBlank @Size(max = 254) String identifier, @NotBlank @Size(max = 12) String code,
                               @NotBlank @Size(max = 128) String newPassword) {}

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    UserView register(@Valid @RequestBody RegisterRequest r) {
        return auth.register(r.email(), r.phone(), r.password(), r.fullName());
    }

    @PostMapping("/login")
    TokenPair login(@Valid @RequestBody LoginRequest r) {
        return auth.login(r.identifier(), r.password());
    }

    @PostMapping("/refresh")
    TokenPair refresh(@Valid @RequestBody RefreshRequest r) {
        return auth.refresh(r.refreshToken());
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void logout(@Valid @RequestBody RefreshRequest r) {
        auth.logout(r.refreshToken());
    }

    @PostMapping("/password-reset/request")
    @ResponseStatus(HttpStatus.ACCEPTED)
    void requestReset(@Valid @RequestBody ResetRequest r) {
        accounts.requestPasswordReset(r.identifier());
    }

    @PostMapping("/password-reset/confirm")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void confirmReset(@Valid @RequestBody ResetConfirmRequest r) {
        accounts.confirmPasswordReset(r.identifier(), r.code(), r.newPassword());
    }
}
