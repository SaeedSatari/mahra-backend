package com.mahra.identity.domain;

import com.mahra.shared.exception.ErrorType;
import com.mahra.shared.exception.MahraException;
import java.util.Locale;
import java.util.regex.Pattern;

/** Canonical forms for contact identifiers: lowercase emails and E.164 phone numbers (Iran-aware). */
public final class ContactNormalizer {
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final Pattern E164 = Pattern.compile("^\\+[1-9]\\d{7,14}$");
    private static final Pattern IR_LOCAL_MOBILE = Pattern.compile("^09\\d{9}$");
    private static final Pattern IR_MOBILE = Pattern.compile("^\\+989\\d{9}$");

    private ContactNormalizer() {}

    public static String email(String raw) {
        String e = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
        if (e.isEmpty() || e.length() > 254 || !EMAIL.matcher(e).matches()) {
            throw new MahraException(ErrorType.VALIDATION, "INVALID_EMAIL", "The email address is not valid.");
        }
        return e;
    }

    /** Accepts Persian/Arabic digits, spaces and dashes; "0912..." and "0098912..." become "+98912...". */
    public static String phone(String raw) {
        String s = asciiDigits(raw == null ? "" : raw).replaceAll("[\\s\\-().]", "");
        if (s.startsWith("00")) {
            s = "+" + s.substring(2);
        } else if (IR_LOCAL_MOBILE.matcher(s).matches()) {
            s = "+98" + s.substring(1);
        }
        if (!E164.matcher(s).matches()) {
            throw new MahraException(ErrorType.VALIDATION, "INVALID_PHONE",
                    "The phone number is not valid. Use international format, e.g. +989121234567.");
        }
        if (s.startsWith("+98") && !IR_MOBILE.matcher(s).matches()) {
            throw new MahraException(ErrorType.VALIDATION, "INVALID_PHONE", "Iranian numbers must be mobile numbers.");
        }
        return s;
    }

    private static String asciiDigits(String in) {
        StringBuilder sb = new StringBuilder(in.length());
        for (char c : in.toCharArray()) {
            sb.append(Character.isDigit(c) ? (char) ('0' + Character.digit(c, 10)) : c);
        }
        return sb.toString();
    }
}
