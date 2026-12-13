package com.bluemoon.identity.dto;

/**
 * Response carrying a one-time generated temporary password (or {@code null} when admin-supplied),
 * redacted in {@link #toString()}.
 */
public record TemporaryPasswordResponse(String temporaryPassword) {

    @Override
    public String toString() {
        return "TemporaryPasswordResponse[temporaryPassword=[REDACTED]]";
    }
}
