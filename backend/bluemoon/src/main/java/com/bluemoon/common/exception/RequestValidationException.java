package com.bluemoon.common.exception;

import org.springframework.http.HttpStatus;

import java.util.List;

/**
 * 400 {@code VALIDATION_ERROR} raised from services when conditional or cross-field request validation fails.
 */
public class RequestValidationException extends ApiException {

    private final List<FieldErrorItem> errors;

    public RequestValidationException(List<FieldErrorItem> errors) {
        super(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Dữ liệu không hợp lệ");
        this.errors = errors == null ? List.of() : List.copyOf(errors);
    }

    public RequestValidationException(String field, String message) {
        this(List.of(new FieldErrorItem(field, message)));
    }

    public List<FieldErrorItem> getErrors() {
        return errors;
    }
}
