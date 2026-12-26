package com.mahra.identity.domain;

import com.mahra.shared.exception.ErrorType;
import com.mahra.shared.exception.MahraException;

public final class PasswordPolicy {
    public static final int MIN_LENGTH = 10;
    public static final int MAX_LENGTH = 128;

    private PasswordPolicy() {}

    public static void validate(String password, String... forbiddenValues) {
        if (password == null || password.length() < MIN_LENGTH || password.length() > MAX_LENGTH) {
            throw weak("Password must be between " + MIN_LENGTH + " and " + MAX_LENGTH + " characters.");
        }
        boolean letter = password.chars().anyMatch(Character::isLetter);
        boolean digit = password.chars().anyMatch(Character::isDigit);
        if (!letter || !digit) {
            throw weak("Password must contain at least one letter and one digit.");
        }
        for (String f : forbiddenValues) {
            if (f != null && password.equalsIgnoreCase(f)) {
                throw weak("Password must not match your email address or phone number.");
            }
        }
    }

    private static MahraException weak(String message) {
        return new MahraException(ErrorType.VALIDATION, "WEAK_PASSWORD", message);
    }
}
