package com.bluemoon.fee.api;

/**
 * State-transition contract used by {@code billing} when publishing ({@code DRAFT -> OPEN})
 * or closing ({@code OPEN -> CLOSED}) a collection period inside its transaction.
 */
public interface PeriodLifecycleService {

    /**
     * Acquires a pessimistic write lock on the collection period row inside the caller's transaction
     * and returns its current snapshot, preventing concurrent publish/close/edit races.
     */
    PeriodInfo lockPeriod(Long periodId);

    PeriodInfo openPeriod(Long periodId);

    PeriodInfo closePeriod(Long periodId);
}
