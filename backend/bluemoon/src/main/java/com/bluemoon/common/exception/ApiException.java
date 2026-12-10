package com.bluemoon.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Base exception for expected business and HTTP errors. Throw it (or a subclass) from services;
 * {@link GlobalExceptionHandler} turns it into an {@link ApiError} with this status and code.
 * Modules use their own codes, e.g. {@code new BusinessRuleException("LAST_ADMIN", ...)}.
 */
public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    public ApiException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }
}
