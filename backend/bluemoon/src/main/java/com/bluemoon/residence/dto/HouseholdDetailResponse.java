package com.bluemoon.residence.dto;

import com.bluemoon.residence.entity.Household;
import com.bluemoon.residence.entity.RelationToHead;
import com.bluemoon.residence.entity.Resident;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

/**
 * Detailed household view returned by {@code GET /api/households/{id}} (and household write endpoints).
 * Active members are ordered with {@link RelationToHead#HEAD} first, then by {@code dateOfBirth} ascending
 * and {@code id} ascending.
 */
public record HouseholdDetailResponse(
        Long id,
        Long apartmentId,
        String apartmentCode,
        LocalDate moveInDate,
        LocalDate moveOutDate,
        HeadSummary head,
        long activeMemberCount,
        List<ResidentResponse> members
) {

    private static final Comparator<Resident> MEMBER_ORDER = Comparator
            .comparing((Resident resident) -> resident.getRelationToHead() != RelationToHead.HEAD)
            .thenComparing(Resident::getDateOfBirth, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(Resident::getId, Comparator.nullsLast(Comparator.naturalOrder()));

    public static HouseholdDetailResponse of(Household household, List<Resident> activeMembers) {
        List<Resident> sortedMembers = activeMembers.stream()
                .sorted(MEMBER_ORDER)
                .toList();
        HeadSummary head = sortedMembers.stream()
                .filter(resident -> resident.getRelationToHead() == RelationToHead.HEAD)
                .findFirst()
                .map(HeadSummary::from)
                .orElse(null);
        List<ResidentResponse> memberResponses = sortedMembers.stream()
                .map(ResidentResponse::of)
                .toList();
        return new HouseholdDetailResponse(
                household.getId(),
                household.getApartment().getId(),
                household.getApartment().getCode(),
                household.getMoveInDate(),
                household.getMoveOutDate(),
                head,
                sortedMembers.size(),
                memberResponses
        );
    }
}
