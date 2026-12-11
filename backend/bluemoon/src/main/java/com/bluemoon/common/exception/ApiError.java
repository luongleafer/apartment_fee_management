package com.bluemoon.common.exception;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Error body returned by every failing request: {@code {code, message, errors, timestamp}}, never a
 * {@code status} field and never a stack trace (docs/knowledge-base/04-api-conventions.md).
 * {@code errors} is empty unless the error is a field validation error.
 */
public record ApiError(
        String code,
        String message,
        List<FieldErrorItem> errors,
        LocalDateTime timestamp
) {
}
