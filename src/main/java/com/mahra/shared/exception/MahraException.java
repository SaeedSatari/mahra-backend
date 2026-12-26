package com.mahra.shared.exception;

/** Base class for expected business failures. Safe to surface: message must contain no internals. */
public class MahraException extends RuntimeException {
    private final ErrorType type;
    private final String code;

    public MahraException(ErrorType type, String code, String message) {
        super(message);
        this.type = type;
        this.code = code;
    }

    public ErrorType type() { return type; }
    public String code() { return code; }
}
