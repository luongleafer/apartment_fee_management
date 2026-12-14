package com.bluemoon.fee.repository;

import com.bluemoon.fee.api.PeriodType;
import com.bluemoon.fee.entity.CollectionPeriod;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/**
 * Persistence access for {@link CollectionPeriod}. Internal to {@code com.bluemoon.fee}.
 */
public interface CollectionPeriodRepository
        extends JpaRepository<CollectionPeriod, Long>, JpaSpecificationExecutor<CollectionPeriod> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM CollectionPeriod p WHERE p.id = :id")
    Optional<CollectionPeriod> findByIdForUpdate(@Param("id") Long id);

    @Query("SELECT p.id FROM CollectionPeriod p WHERE p.type = :type")
    List<Long> findIdsByType(@Param("type") PeriodType type);
}
