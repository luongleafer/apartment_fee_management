package com.bluemoon.residence.repository;

import com.bluemoon.residence.entity.Apartment;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data repository for {@link Apartment}. Only the residence module may use it.
 */
public interface ApartmentRepository extends JpaRepository<Apartment, Long> {
}
