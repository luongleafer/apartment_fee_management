package com.bluemoon.residence.repository;

import com.bluemoon.residence.entity.TempResidence;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

/**
 * Spring Data repository for {@link TempResidence}. Only the residence module may use it.
 */
public interface TempResidenceRepository extends JpaRepository<TempResidence, Long> {

    List<TempResidence> findByResidentIdAndFromDateGreaterThanEqual(Long residentId, LocalDate fromDate);
}
