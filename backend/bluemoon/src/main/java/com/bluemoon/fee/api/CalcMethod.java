package com.bluemoon.fee.api;

/**
 * How a fee type computes the amount due for a household.
 */
public enum CalcMethod {
    PER_M2,
    FIXED,
    VOLUNTARY,
    PER_VEHICLE,
    IMPORTED
}
