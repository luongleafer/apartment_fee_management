package com.bluemoon.fee.api;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Read-only query contract that {@code fee} exposes to other modules (e.g. {@code billing})
 * so they never depend on {@code fee.entity} or {@code fee.repository}.
 */
public interface FeeQueryService {

    FeeTypeInfo getFeeType(Long feeTypeId);

    Map<Long, FeeTypeInfo> getFeeTypes(Collection<Long> feeTypeIds);

    Set<Long> findFeeTypeIdsByCalcMethod(CalcMethod calcMethod);

    PeriodInfo getPeriod(Long periodId);

    Map<Long, PeriodInfo> getPeriods(Collection<Long> periodIds);

    Set<Long> findPeriodIdsByType(PeriodType type);

    List<PeriodFeeInfo> getPeriodFees(Long periodId);

    boolean isFeeInPeriod(Long periodId, Long feeTypeId);
}
