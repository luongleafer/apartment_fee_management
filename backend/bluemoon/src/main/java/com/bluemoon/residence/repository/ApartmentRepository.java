package com.bluemoon.residence.repository;

import com.bluemoon.residence.api.ApartmentSummaryDTO;
import com.bluemoon.residence.api.BillingApartmentDTO;
import com.bluemoon.residence.entity.Apartment;
import com.bluemoon.residence.entity.ApartmentStatus;
import com.bluemoon.residence.entity.ApartmentType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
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

    @Query("""
            select new com.bluemoon.residence.api.ApartmentSummaryDTO(a.id, a.code)
            from Apartment a
            where a.id in :ids
            """)
    List<ApartmentSummaryDTO> findSummariesByIds(@Param("ids") Collection<Long> ids);

    @Query("""
            select a from Apartment a
            where (:pattern is null or lower(a.code) like lower(:pattern) escape '\\')
              and (:floor is null or a.floor = :floor)
              and (:status is null or a.status = :status)
              and (:type is null or a.type = :type)
            """)
    Page<Apartment> search(
            @Param("pattern") String pattern,
            @Param("floor") Integer floor,
            @Param("status") ApartmentStatus status,
            @Param("type") ApartmentType type,
            Pageable pageable
    );

    @Query("select distinct a.floor from Apartment a order by a.floor asc")
    List<Integer> findDistinctFloors();

    boolean existsByCodeIgnoreCase(String code);

    boolean existsByCodeIgnoreCaseAndIdNot(String code, Long id);
}
