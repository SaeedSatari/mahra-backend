package com.mahra.shared.exception;

/** Transport-agnostic error categories; mapped to HTTP statuses at the API edge. */
public enum ErrorType {
    VALIDATION, UNAUTHORIZED, FORBIDDEN, NOT_FOUND, CONFLICT, UNPROCESSABLE, TOO_MANY_REQUESTS
}
