package com.bluemoon.residence.api;

import java.util.List;

public interface HouseholdQueryService {

    List<BillingHouseholdDTO> getActiveHouseholdsForBilling();
}
