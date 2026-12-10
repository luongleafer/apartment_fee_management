package com.bluemoon.common.exception;

import org.springframework.http.HttpStatus;

/**
 * 409: the request conflicts with existing data (duplicate code, stale state). Default code {@code CONFLICT}.
 */
public class ConflictException extends ApiException {

    public ConflictException(String message) {
        super(HttpStatus.CONFLICT, "CONFLICT", message);
    }

    public ConflictException(String code, String message) {
        super(HttpStatus.CONFLICT, code, message);
    }
}
