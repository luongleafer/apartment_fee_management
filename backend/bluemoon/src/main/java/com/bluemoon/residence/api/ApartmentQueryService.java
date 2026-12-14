package com.bluemoon.residence.api;

import java.util.List;
import java.util.Optional;

/**
 * Public contract of the residence module for billing (02-architecture.md, "Điểm nối giữa residence và billing";
 * ADR 0009).
 * <p>Billing must use only this interface and {@link BillingApartmentDTO}, never residence entities or repositories.
 */
public interface ApartmentQueryService {

    /**
     * Returns every apartment, vacant ones included, ordered by apartment code: mandatory fees are issued
     * per apartment, whether or not a household lives there (ADR 0009).
     */
    List<BillingApartmentDTO> getApartmentsForBilling();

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
