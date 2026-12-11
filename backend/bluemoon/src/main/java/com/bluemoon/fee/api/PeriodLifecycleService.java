package com.bluemoon.fee.api;

/**
 * State-transition contract used by {@code billing} when publishing ({@code DRAFT -> OPEN})
 * or closing ({@code OPEN -> CLOSED}) a collection period inside its transaction.
 */
public interface PeriodLifecycleService {

    PeriodInfo openPeriod(Long periodId);

    PeriodInfo closePeriod(Long periodId);
}
