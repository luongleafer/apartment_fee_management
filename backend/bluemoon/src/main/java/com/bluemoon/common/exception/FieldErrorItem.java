package com.bluemoon.common.exception;

/**
 * One invalid field in a {@code VALIDATION_ERROR} response.
 */
public record FieldErrorItem(String field, String message) {
}
