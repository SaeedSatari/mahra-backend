package com.mahra.identity.domain;

import com.mahra.identity.Role;
import com.mahra.shared.exception.ErrorType;
import com.mahra.shared.exception.MahraException;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "users")
public class User {
    @Id
    private UUID id;
    private String email;
    private String phone;
    @Column(name = "password_hash", nullable = false)
    private String passwordHash;
    @Column(name = "full_name", nullable = false)
    private String fullName;
    @Enumerated(EnumType.STRING)
    private UserStatus status;
    private boolean emailVerified;
    private boolean phoneVerified;
    private Instant createdAt;
    private Instant updatedAt;
    @Version
    private Long version;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "user_roles", joinColumns = @JoinColumn(name = "user_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "role")
    private Set<Role> roles = new HashSet<>();

    protected User() {}

    public static User register(String email, String phone, String passwordHash, String fullName, Instant now) {
        if (email == null && phone == null) {
            throw new MahraException(ErrorType.VALIDATION, "CONTACT_REQUIRED",
                    "An email address or a phone number is required.");
        }
        User u = new User();
        u.id = UUID.randomUUID();
        u.email = email;
        u.phone = phone;
        u.passwordHash = passwordHash;
        u.fullName = fullName;
        u.status = UserStatus.ACTIVE;
        u.roles.add(Role.CUSTOMER);
        u.createdAt = now;
        u.updatedAt = now;
        return u;
    }

    public UUID id() { return id; }
    public String email() { return email; }
    public String phone() { return phone; }
    public String passwordHash() { return passwordHash; }
    public String fullName() { return fullName; }
    public UserStatus status() { return status; }
    public boolean emailVerified() { return emailVerified; }
    public boolean phoneVerified() { return phoneVerified; }
    public Set<Role> roles() { return Collections.unmodifiableSet(roles); }
    public boolean isActive() { return status == UserStatus.ACTIVE; }
    public boolean hasRole(Role role) { return roles.contains(role); }

    public void changePassword(String newHash, Instant now) {
        this.passwordHash = newHash;
        this.updatedAt = now;
    }

    public void rename(String newName, Instant now) {
        this.fullName = newName;
        this.updatedAt = now;
    }

    public void suspend(Instant now) {
        this.status = UserStatus.SUSPENDED;
        this.updatedAt = now;
    }

    public void activate(Instant now) {
        this.status = UserStatus.ACTIVE;
        this.updatedAt = now;
    }

    public void grant(Role role, Instant now) {
        if (roles.add(role)) {
            this.updatedAt = now;
        }
    }

    public void revoke(Role role, Instant now) {
        if (roles.remove(role)) {
            this.updatedAt = now;
        }
    }

    public void markEmailVerified(Instant now) {
        this.emailVerified = true;
        this.updatedAt = now;
    }

    public void markPhoneVerified(Instant now) {
        this.phoneVerified = true;
        this.updatedAt = now;
    }
}
