package com.bluemoon.common.exception;

import java.time.LocalDateTime;
import java.util.List;

public record ApiError(
        String code,
        String message,
        List<FieldErrorItem> errors,
        LocalDateTime timestamp
) {
}
