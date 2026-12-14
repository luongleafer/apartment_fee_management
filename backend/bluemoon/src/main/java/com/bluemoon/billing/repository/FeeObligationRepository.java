package com.bluemoon.billing.repository;

import com.bluemoon.billing.entity.FeeObligation;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

/**
 * Persistence access for {@link FeeObligation}. Internal to {@code com.bluemoon.billing}.
 */
public interface FeeObligationRepository
        extends JpaRepository<FeeObligation, Long>, JpaSpecificationExecutor<FeeObligation> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM FeeObligation o WHERE o.id = :id")
    Optional<FeeObligation> findByIdForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT o
            FROM FeeObligation o
            WHERE o.periodId = :periodId
              AND o.feeTypeId = :feeTypeId
              AND o.apartmentId = :apartmentId
            """)
    Optional<FeeObligation> findByPeriodIdAndFeeTypeIdAndApartmentIdForUpdate(
            @Param("periodId") Long periodId,
            @Param("feeTypeId") Long feeTypeId,
            @Param("apartmentId") Long apartmentId
    );
}
