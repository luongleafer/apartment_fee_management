package com.bluemoon.residence.dto;

import com.bluemoon.residence.entity.ApartmentOwner;

/**
 * Compact summary of an apartment's current primary owner embedded in apartment responses.
 */
public record OwnerSummary(
        Long id,
        String fullName,
        String phone
) {

    public static OwnerSummary from(ApartmentOwner owner) {
        return new OwnerSummary(
                owner.getId(),
                owner.getFullName(),
                owner.getPhone()
        );
    }
}
