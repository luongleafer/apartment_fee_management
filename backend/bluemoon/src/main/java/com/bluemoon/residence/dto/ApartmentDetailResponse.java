package com.bluemoon.residence.dto;

import com.bluemoon.residence.entity.Apartment;
import com.bluemoon.residence.entity.ApartmentOwner;
import com.bluemoon.residence.entity.ApartmentStatus;
import com.bluemoon.residence.entity.ApartmentType;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;

/**
 * Detailed apartment view returned by {@code GET /api/apartments/{id}} (and write endpoints).
 * Current owners are ordered with the primary owner first, then by {@code fromDate} ascending and {@code id} ascending.
 */
public record ApartmentDetailResponse(
        Long id,
        String code,
        Integer floor,
        BigDecimal areaM2,
        ApartmentType type,
        ApartmentStatus status,
        OwnerSummary primaryOwner,
        List<OwnerResponse> currentOwners
) {

    private static final Comparator<ApartmentOwner> CURRENT_OWNER_ORDER = Comparator
            .comparing(ApartmentOwner::isPrimary).reversed()
            .thenComparing(ApartmentOwner::getFromDate, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(ApartmentOwner::getId, Comparator.nullsLast(Comparator.naturalOrder()));

    public static ApartmentDetailResponse of(Apartment apartment, List<ApartmentOwner> currentOwners) {
        List<ApartmentOwner> sortedOwners = currentOwners.stream()
                .sorted(CURRENT_OWNER_ORDER)
                .toList();
        OwnerSummary primaryOwner = sortedOwners.stream()
                .filter(ApartmentOwner::isPrimary)
                .findFirst()
                .map(OwnerSummary::from)
                .orElse(null);
        List<OwnerResponse> ownerResponses = sortedOwners.stream()
                .map(OwnerResponse::from)
                .toList();
        return new ApartmentDetailResponse(
                apartment.getId(),
                apartment.getCode(),
                apartment.getFloor(),
                apartment.getAreaM2(),
                apartment.getType(),
                apartment.getStatus(),
                primaryOwner,
                ownerResponses
        );
    }
}
