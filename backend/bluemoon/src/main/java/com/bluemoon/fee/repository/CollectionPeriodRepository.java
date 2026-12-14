package com.bluemoon.fee.repository;

import com.bluemoon.fee.entity.CollectionPeriod;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

/**
 * Persistence access for {@link CollectionPeriod}. Internal to {@code com.bluemoon.fee}.
 */
public interface CollectionPeriodRepository
        extends JpaRepository<CollectionPeriod, Long>, JpaSpecificationExecutor<CollectionPeriod> {
}
