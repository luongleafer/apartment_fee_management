package com.bluemoon.identity.entity;

/**
 * {@code LOCKED} accounts cannot log in and their existing tokens are refused on the next request.
 */
public enum AccountStatus {
    ACTIVE,
    LOCKED
}
