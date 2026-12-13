package com.bluemoon.residence.repository;

import com.bluemoon.residence.entity.ApartmentOwner;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data repository for {@link ApartmentOwner}. Only the residence module may use it.
 */
public interface ApartmentOwnerRepository extends JpaRepository<ApartmentOwner, Long> {
}
