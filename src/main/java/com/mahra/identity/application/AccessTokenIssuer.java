package com.mahra.identity.application;

import com.mahra.identity.Role;
import java.util.Set;
import java.util.UUID;

/** Port: how access tokens are produced (JWT today). */
public interface AccessTokenIssuer {
    AccessToken issue(UUID userId, Set<Role> roles);
}
