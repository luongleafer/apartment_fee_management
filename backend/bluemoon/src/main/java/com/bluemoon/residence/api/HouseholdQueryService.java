package com.bluemoon.residence.api;

import java.util.List;

/**
 * Public contract of the residence module for billing (02-architecture.md, "Điểm nối giữa residence và billing").
 * <p>Not implemented yet: the residence module provides the implementation; until then billing tests mock it.
 * Billing must use only this interface and {@link BillingHouseholdDTO}, never residence entities or repositories.
 */
public interface HouseholdQueryService {

    List<BillingHouseholdDTO> getActiveHouseholdsForBilling();
}
