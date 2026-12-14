package com.bluemoon.residence.repository;

/**
 * Projection holding an apartment's active household id and its active {@code HEAD} resident (if any).
 */
public record ActiveHouseholdHeadProjection(
        Long apartmentId,
        Long householdId,
        Long headResidentId,
        String headFullName
) {
}
