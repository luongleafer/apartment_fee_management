package com.bluemoon.residence.api;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Public contract of the residence module for billing (02-architecture.md, "Điểm nối giữa residence và billing";
 * ADR 0009).
 * <p>Billing must use only this interface and the DTOs in {@code com.bluemoon.residence.api},
 * never residence entities or repositories.
 */
public interface ApartmentQueryService {

    /**
     * Returns every apartment, vacant ones included, ordered by apartment code: mandatory fees are issued
     * per apartment, whether or not a household lives there (ADR 0009).
     */
    List<BillingApartmentDTO> getApartmentsForBilling();

    /**
     * Looks up apartment id/code summaries by id in one query, avoiding full-table loads when enriching
     * paged obligations or payments.
     *
     * @param apartmentIds apartment ids; {@code null} elements are ignored, duplicates are allowed
     * @return summaries keyed by apartment id; missing ids are absent from the map; empty/null input returns an empty map
     */
    Map<Long, ApartmentSummaryDTO> getApartmentSummaries(Collection<Long> apartmentIds);

    /**
     * Resolves billing notice recipients at print time for a batch of apartments (ADR 0009):
     * the active household's {@code HEAD} resident when the apartment is occupied, or the current primary owner
     * when the apartment is vacant.
     *
     * @param apartmentIds apartment ids; {@code null} elements are ignored, duplicates are allowed
     * @return recipients keyed by apartment id; missing apartment ids are absent from the map; empty/null input returns an empty map
     */
    Map<Long, NoticeRecipientDTO> getNoticeRecipients(Collection<Long> apartmentIds);

    /**
     * Returns the id of the household currently living in the given apartment ({@code move_out_date IS NULL}),
     * or empty if the apartment has no active household.
     *
     * @throws com.bluemoon.common.exception.NotFoundException if no apartment with {@code apartmentId} exists
     */
    Optional<Long> findActiveHouseholdId(Long apartmentId);

    /**
     * Returns the id of the apartment that the given household belongs to.
     *
     * @throws com.bluemoon.common.exception.NotFoundException if no household with {@code householdId} exists
     */
    Long getApartmentIdOfHousehold(Long householdId);
}
