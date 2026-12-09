package com.bluemoon.residence.api;

import java.math.BigDecimal;

public record BillingHouseholdDTO(
        Long householdId,
        String apartmentCode,
        BigDecimal areaM2,
        int motorbikeCount,
        int carCount
) {
}
