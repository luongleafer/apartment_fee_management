package com.bluemoon.residence.entity;

/**
 * Type of resident change event recorded in {@code residence_change} (ADR 0007).
 */
public enum ResidenceChangeType {
    BIRTH,
    DEATH,
    MOVE_IN,
    MOVE_OUT,
    TRANSFER,
    HEAD_CHANGE
}
