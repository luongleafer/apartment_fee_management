package com.bluemoon.residence.api;

import java.util.List;

/**
 * Public contract of the residence module for billing (02-architecture.md, "Điểm nối giữa residence và billing";
 * ADR 0009).
 * <p>Not implemented yet: the residence module provides the implementation; until then billing tests mock it.
 * Billing must use only this interface and {@link BillingApartmentDTO}, never residence entities or repositories.
 */
public interface ApartmentQueryService {

    /**
     * Returns every apartment, vacant ones included, ordered by apartment code: mandatory fees are issued
     * per apartment, whether or not a household lives there (ADR 0009).
     */
    List<BillingApartmentDTO> getApartmentsForBilling();
}
