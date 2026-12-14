package com.bluemoon.residence.service;

import com.bluemoon.residence.api.ApartmentQueryService;
import com.bluemoon.residence.api.BillingApartmentDTO;
import com.bluemoon.residence.repository.ApartmentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Implementation of the residence module's billing query contract ({@link ApartmentQueryService}, ADR 0009).
 */
@Service
public class ApartmentQueryServiceImpl implements ApartmentQueryService {

    private final ApartmentRepository apartmentRepository;

    public ApartmentQueryServiceImpl(ApartmentRepository apartmentRepository) {
        this.apartmentRepository = apartmentRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<BillingApartmentDTO> getApartmentsForBilling() {
        return apartmentRepository.findAllForBilling();
    }
}
