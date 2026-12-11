package com.bluemoon.fee.api;

import java.util.List;

/**
 * Read-only query contract that {@code fee} exposes to other modules (e.g. {@code billing})
 * so they never depend on {@code fee.entity} or {@code fee.repository}.
 */
public interface FeeQueryService {

    FeeTypeInfo getFeeType(Long feeTypeId);

    PeriodInfo getPeriod(Long periodId);

    List<PeriodFeeInfo> getPeriodFees(Long periodId);

    boolean isFeeInPeriod(Long periodId, Long feeTypeId);
}
