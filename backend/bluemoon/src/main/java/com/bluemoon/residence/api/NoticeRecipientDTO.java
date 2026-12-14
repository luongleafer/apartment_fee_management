package com.bluemoon.residence.api;

/**
 * Recipient and current occupancy details resolved at print time for one apartment's billing notice (ADR 0009):
 * the active household's {@code HEAD} resident ({@link NoticeRecipientType#HOUSEHOLD_HEAD}) if the apartment
 * is currently occupied, or its current primary owner ({@link NoticeRecipientType#PRIMARY_OWNER}) if vacant.
 *
 * @param activeHouseholdId the household currently living in the apartment, or {@code null} if vacant
 * @param fullName          recipient display name, or {@code null} if neither household head nor primary owner exists
 * @param phone             recipient phone number when available (from {@code apartment_owner}), otherwise {@code null}
 * @param type              whether the recipient is the household head or the primary owner, or {@code null} if unavailable
 */
public record NoticeRecipientDTO(
        Long apartmentId,
        String apartmentCode,
        Long activeHouseholdId,
        String fullName,
        String phone,
        NoticeRecipientType type
) {
}
