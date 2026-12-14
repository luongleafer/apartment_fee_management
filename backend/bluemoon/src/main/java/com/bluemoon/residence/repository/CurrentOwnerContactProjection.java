package com.bluemoon.residence.repository;

/**
 * Lightweight projection of a current {@link com.bluemoon.residence.entity.ApartmentOwner}
 * used to resolve billing notice recipients without loading full owner entities.
 */
public record CurrentOwnerContactProjection(
        Long apartmentId,
        String fullName,
        String phone,
        Long residentId,
        boolean primary
) {
}
