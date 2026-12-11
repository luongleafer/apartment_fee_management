package com.bluemoon.residence.api;

import java.math.BigDecimal;

/**
 * What billing needs about one active household to compute fees: area for {@code PER_M2} fees and
 * vehicle counts for {@code PER_VEHICLE} fees (v2).
 */
public record BillingHouseholdDTO(
        Long householdId,
        String apartmentCode,
        BigDecimal areaM2,
        int motorbikeCount,
        int carCount
) {
}
