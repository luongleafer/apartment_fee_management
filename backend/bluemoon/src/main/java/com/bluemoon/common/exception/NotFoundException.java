package com.bluemoon.common.exception;

import org.springframework.http.HttpStatus;

/**
 * 404 {@code NOT_FOUND}: the requested record does not exist.
 */
public class NotFoundException extends ApiException {

    public NotFoundException(String message) {
        super(HttpStatus.NOT_FOUND, "NOT_FOUND", message);
    }
}
