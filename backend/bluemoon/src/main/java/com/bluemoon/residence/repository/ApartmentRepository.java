package com.bluemoon.residence.repository;

import com.bluemoon.residence.api.BillingApartmentDTO;
import com.bluemoon.residence.entity.Apartment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

/**
 * Spring Data repository for {@link Apartment}. Only the residence module may use it.
 */
public interface ApartmentRepository extends JpaRepository<Apartment, Long> {

    @Query("""
            select new com.bluemoon.residence.api.BillingApartmentDTO(
                a.id, a.code, a.areaM2, h.id
            )
            from Apartment a
            left join Household h on h.apartment = a and h.moveOutDate is null
            order by a.code asc
            """)
    List<BillingApartmentDTO> findAllForBilling();
}
