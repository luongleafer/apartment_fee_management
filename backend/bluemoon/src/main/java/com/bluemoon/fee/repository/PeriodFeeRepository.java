package com.bluemoon.fee.repository;

import com.bluemoon.fee.entity.PeriodFee;
import com.bluemoon.fee.entity.PeriodFeeId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

/**
 * Persistence access for {@link PeriodFee}. Internal to {@code com.bluemoon.fee}.
 */
public interface PeriodFeeRepository extends JpaRepository<PeriodFee, PeriodFeeId> {

    @Query("""
            SELECT pf
            FROM PeriodFee pf
            JOIN FETCH pf.feeType
            WHERE pf.id.periodId = :periodId
            ORDER BY pf.id.feeTypeId ASC
            """)
    List<PeriodFee> findAllByPeriodIdWithFeeType(@Param("periodId") Long periodId);

    boolean existsByIdFeeTypeId(Long feeTypeId);
}
