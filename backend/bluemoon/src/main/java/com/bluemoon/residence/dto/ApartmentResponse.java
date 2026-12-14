package com.bluemoon.residence.dto;

import com.bluemoon.residence.entity.Apartment;
import com.bluemoon.residence.entity.ApartmentOwner;
import com.bluemoon.residence.entity.ApartmentStatus;
import com.bluemoon.residence.entity.ApartmentType;

import java.math.BigDecimal;

/**
 * Apartment item returned by {@code GET /api/apartments}.
 */
public record ApartmentResponse(
        Long id,
        String code,
        Integer floor,
        BigDecimal areaM2,
        ApartmentType type,
        ApartmentStatus status,
        OwnerSummary primaryOwner
) {

    public static ApartmentResponse of(Apartment apartment, ApartmentOwner primaryOwnerOrNull) {
        return new ApartmentResponse(
                apartment.getId(),
                apartment.getCode(),
                apartment.getFloor(),
                apartment.getAreaM2(),
                apartment.getType(),
                apartment.getStatus(),
                primaryOwnerOrNull != null ? OwnerSummary.from(primaryOwnerOrNull) : null
        );
    }
}
