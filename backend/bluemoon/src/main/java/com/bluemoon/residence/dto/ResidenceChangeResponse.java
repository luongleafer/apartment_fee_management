package com.bluemoon.residence.dto;

import com.bluemoon.identity.api.AccountSummaryDTO;
import com.bluemoon.residence.entity.RelationToHead;
import com.bluemoon.residence.entity.ResidenceChange;
import com.bluemoon.residence.entity.ResidenceChangeType;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Residence change history entry returned by {@code GET /api/residents/{id}/changes} and change write endpoints.
 */
public record ResidenceChangeResponse(
        Long id,
        ResidenceChangeType type,
        Long residentId,
        Long householdId,
        Long fromHouseholdId,
        Long previousHeadId,
        RelationToHead relationToHead,
        LocalDate changeDate,
        String note,
        AccountRef recordedBy,
        LocalDateTime createdAt,
        LocalDate originalChangeDate,
        LocalDateTime correctedAt,
        AccountRef correctedBy
) {

    public static ResidenceChangeResponse of(ResidenceChange change, Map<Long, AccountSummaryDTO> accounts) {
        return new ResidenceChangeResponse(
                change.getId(),
                change.getType(),
                change.getResident().getId(),
                change.getHousehold().getId(),
                change.getFromHousehold() != null ? change.getFromHousehold().getId() : null,
                change.getPreviousHead() != null ? change.getPreviousHead().getId() : null,
                change.getRelationToHead(),
                change.getChangeDate(),
                change.getNote(),
                AccountRef.from(change.getRecordedBy(), accounts),
                change.getCreatedAt(),
                change.getOriginalChangeDate(),
                change.getCorrectedAt(),
                AccountRef.from(change.getCorrectedBy(), accounts)
        );
    }

    public static List<ResidenceChangeResponse> of(
            List<ResidenceChange> changes,
            Map<Long, AccountSummaryDTO> accounts
    ) {
        return changes.stream()
                .map(change -> of(change, accounts))
                .toList();
    }
}
