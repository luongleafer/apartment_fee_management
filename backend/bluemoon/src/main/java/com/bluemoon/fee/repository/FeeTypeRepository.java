package com.bluemoon.fee.repository;

import com.bluemoon.fee.api.CalcMethod;
import com.bluemoon.fee.entity.FeeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

/**
 * Persistence access for {@link FeeType}. Internal to {@code com.bluemoon.fee}.
 */
public interface FeeTypeRepository extends JpaRepository<FeeType, Long>, JpaSpecificationExecutor<FeeType> {

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);

    @Query("SELECT f.id FROM FeeType f WHERE f.calcMethod = :calcMethod")
    List<Long> findIdsByCalcMethod(@Param("calcMethod") CalcMethod calcMethod);
}
