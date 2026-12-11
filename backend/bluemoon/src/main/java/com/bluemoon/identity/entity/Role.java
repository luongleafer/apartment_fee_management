package com.bluemoon.identity.entity;

/**
 * Board member roles. Stored as a string; exposed in the JWT {@code role} claim and as authority {@code ROLE_<name>}.
 */
public enum Role {
    ADMIN,
    ACCOUNTANT,
    STAFF
}
