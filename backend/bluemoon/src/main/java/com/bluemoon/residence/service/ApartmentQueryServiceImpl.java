package com.bluemoon.residence.service;

import com.bluemoon.common.exception.NotFoundException;
import com.bluemoon.residence.api.ApartmentQueryService;
import com.bluemoon.residence.api.BillingApartmentDTO;
import com.bluemoon.residence.repository.ApartmentRepository;
import com.bluemoon.residence.repository.HouseholdRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * Implementation of the residence module's cross-module query contract ({@link ApartmentQueryService}, ADR 0009).
 */
@Service
public class ApartmentQueryServiceImpl implements ApartmentQueryService {

    private final ApartmentRepository apartmentRepository;
    private final HouseholdRepository householdRepository;

    public ApartmentQueryServiceImpl(
            ApartmentRepository apartmentRepository,
            HouseholdRepository householdRepository
    ) {
        this.apartmentRepository = apartmentRepository;
        this.householdRepository = householdRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<BillingApartmentDTO> getApartmentsForBilling() {
        return apartmentRepository.findAllForBilling();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Long> findActiveHouseholdId(Long apartmentId) {
        if (apartmentId == null || !apartmentRepository.existsById(apartmentId)) {
            throw new NotFoundException("Không tìm thấy căn hộ");
        }
        return householdRepository.findActiveIdByApartmentId(apartmentId);
    }

    @Override
    @Transactional(readOnly = true)
    public Long getApartmentIdOfHousehold(Long householdId) {
        if (householdId == null) {
            throw new NotFoundException("Không tìm thấy hộ gia đình");
        }
        return householdRepository.findApartmentIdById(householdId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy hộ gia đình"));
    }
}
