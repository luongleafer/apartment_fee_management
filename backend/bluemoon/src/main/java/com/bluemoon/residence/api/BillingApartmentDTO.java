package com.bluemoon.residence.api;

import java.math.BigDecimal;

/**
 * What billing needs about one apartment to issue fees: its area for {@code PER_M2} fees and the household
 * living there now, which billing keeps on the obligation as a snapshot. Vehicle counts for
 * {@code PER_VEHICLE} fees come in v2.
 *
 * @param activeHouseholdId the household living in the apartment now, or {@code null} if the apartment is vacant
 */
public record BillingApartmentDTO(
        Long apartmentId,
        String apartmentCode,
        BigDecimal areaM2,
        Long activeHouseholdId
) {
}
