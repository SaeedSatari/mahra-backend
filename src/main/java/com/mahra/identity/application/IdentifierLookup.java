package com.mahra.identity.application;

import com.mahra.identity.domain.ContactNormalizer;
import com.mahra.identity.domain.User;
import com.mahra.identity.domain.UserRepository;
import com.mahra.shared.exception.MahraException;
import java.util.Optional;

final class IdentifierLookup {
    private IdentifierLookup() {}

    /** Resolves "email or phone" to a user; malformed identifiers simply yield no user. */
    static Optional<User> find(UserRepository users, String identifier) {
        String s = identifier == null ? "" : identifier.trim();
        try {
            return s.contains("@") ? users.findByEmail(ContactNormalizer.email(s))
                    : users.findByPhone(ContactNormalizer.phone(s));
        } catch (MahraException e) {
            return Optional.empty();
        }
    }
}
