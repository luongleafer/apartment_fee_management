package com.bluemoon.billing.service;

import com.bluemoon.billing.dto.ObligationResponse;
import com.bluemoon.billing.entity.FeeObligation;
import com.bluemoon.billing.entity.ObligationStatus;
import com.bluemoon.billing.repository.FeeObligationRepository;
import com.bluemoon.common.exception.ApiException;
import com.bluemoon.common.exception.NotFoundException;
import com.bluemoon.common.web.PageResponse;
import com.bluemoon.fee.api.FeeQueryService;
import com.bluemoon.fee.api.FeeTypeInfo;
import com.bluemoon.fee.api.PeriodInfo;
import com.bluemoon.residence.api.ApartmentQueryService;
import com.bluemoon.residence.api.ApartmentSummaryDTO;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Queries {@link FeeObligation} records with cross-module enrichment from {@code fee} and {@code residence}.
 */
@Service
public class ObligationService {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "id", "periodId", "feeTypeId", "apartmentId", "unitPrice", "quantity", "amountDue", "amountPaid"
    );

    private static final Set<String> ALLOWED_HOUSEHOLD_SORT_FIELDS = Set.of(
            "id", "periodId", "feeTypeId", "unitPrice", "quantity", "amountDue", "amountPaid"
    );

    private final FeeObligationRepository feeObligationRepository;
    private final FeeQueryService feeQueryService;
    private final ApartmentQueryService apartmentQueryService;

    public ObligationService(
            FeeObligationRepository feeObligationRepository,
            FeeQueryService feeQueryService,
            ApartmentQueryService apartmentQueryService
    ) {
        this.feeObligationRepository = feeObligationRepository;
        this.feeQueryService = feeQueryService;
        this.apartmentQueryService = apartmentQueryService;
    }

    @Transactional(readOnly = true)
    public ObligationResponse getById(Long id) {
        FeeObligation obligation = feeObligationRepository.findById(id)
                .orElseThrow(() -> obligationNotFound(id));
        PeriodInfo period = feeQueryService.getPeriod(obligation.getPeriodId());
        FeeTypeInfo feeType = feeQueryService.getFeeType(obligation.getFeeTypeId());
        ApartmentSummaryDTO apartment = apartmentQueryService
                .getApartmentSummaries(List.of(obligation.getApartmentId()))
                .get(obligation.getApartmentId());
        return toResponse(obligation, period, feeType, apartment != null ? apartment.code() : null);
    }

    @Transactional(readOnly = true)
    public PageResponse<ObligationResponse> list(
            Long periodId,
            Long feeTypeId,
            Long apartmentId,
            ObligationStatus status,
            Pageable pageable
    ) {
        validateSort(pageable.getSort(), ALLOWED_SORT_FIELDS);
        Specification<FeeObligation> spec = buildSpec(periodId, feeTypeId, apartmentId, null, status);
        Page<FeeObligation> page = feeObligationRepository.findAll(spec, pageable);
        return toPageResponse(page);
    }

    @Transactional(readOnly = true)
    public PageResponse<ObligationResponse> listByHousehold(
            Long householdId,
            Long periodId,
            Long feeTypeId,
            ObligationStatus status,
            Pageable pageable
    ) {
        validateSort(pageable.getSort(), ALLOWED_HOUSEHOLD_SORT_FIELDS);
        // Verify household exists (throws 404 "Không tìm thấy hộ gia đình" if missing).
        apartmentQueryService.getApartmentIdOfHousehold(householdId);

        Specification<FeeObligation> spec = buildSpec(periodId, feeTypeId, null, householdId, status);
        Page<FeeObligation> page = feeObligationRepository.findAll(spec, pageable);
        return toPageResponse(page);
    }

    private PageResponse<ObligationResponse> toPageResponse(Page<FeeObligation> page) {
        if (page.isEmpty()) {
            return new PageResponse<>(
                    List.of(),
                    page.getNumber(),
                    page.getSize(),
                    page.getTotalElements(),
                    page.getTotalPages()
            );
        }

        List<FeeObligation> content = page.getContent();
        Set<Long> periodIds = content.stream()
                .map(FeeObligation::getPeriodId)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        Set<Long> feeTypeIds = content.stream()
                .map(FeeObligation::getFeeTypeId)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        Set<Long> apartmentIds = content.stream()
                .map(FeeObligation::getApartmentId)
                .collect(Collectors.toCollection(LinkedHashSet::new));

        Map<Long, PeriodInfo> periodsById = feeQueryService.getPeriods(periodIds);
        Map<Long, FeeTypeInfo> feeTypesById = feeQueryService.getFeeTypes(feeTypeIds);
        Map<Long, ApartmentSummaryDTO> apartmentsById = apartmentQueryService.getApartmentSummaries(apartmentIds);

        List<ObligationResponse> items = content.stream()
                .map(obligation -> {
                    ApartmentSummaryDTO apartment = apartmentsById.get(obligation.getApartmentId());
                    return toResponse(
                            obligation,
                            periodsById.get(obligation.getPeriodId()),
                            feeTypesById.get(obligation.getFeeTypeId()),
                            apartment != null ? apartment.code() : null
                    );
                })
                .toList();

        return new PageResponse<>(
                items,
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages()
        );
    }

    private static Specification<FeeObligation> buildSpec(
            Long periodId,
            Long feeTypeId,
            Long apartmentId,
            Long householdId,
            ObligationStatus status
    ) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (periodId != null) {
                predicates.add(cb.equal(root.get("periodId"), periodId));
            }
            if (feeTypeId != null) {
                predicates.add(cb.equal(root.get("feeTypeId"), feeTypeId));
            }
            if (apartmentId != null) {
                predicates.add(cb.equal(root.get("apartmentId"), apartmentId));
            }
            if (householdId != null) {
                predicates.add(cb.equal(root.get("householdId"), householdId));
            }
            if (status != null) {
                switch (status) {
                    case UNPAID -> predicates.add(cb.equal(root.get("amountPaid"), 0L));
                    case PARTIAL -> predicates.add(cb.and(
                            cb.greaterThan(root.get("amountPaid"), 0L),
                            cb.lessThan(root.get("amountPaid"), root.get("amountDue"))
                    ));
                    case PAID -> predicates.add(cb.equal(root.get("amountPaid"), root.get("amountDue")));
                }
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static void validateSort(Sort sort, Set<String> allowedFields) {
        for (Sort.Order order : sort) {
            if (!allowedFields.contains(order.getProperty())) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "VALIDATION_ERROR",
                        "Trường sắp xếp không hợp lệ: " + order.getProperty()
                );
            }
        }
    }

    private static ObligationResponse toResponse(
            FeeObligation obligation,
            PeriodInfo period,
            FeeTypeInfo feeType,
            String apartmentCode
    ) {
        ObligationResponse.CollectionPeriodSummary periodSummary = period != null
                ? new ObligationResponse.CollectionPeriodSummary(
                period.id(),
                period.name(),
                period.type(),
                period.startDate(),
                period.endDate(),
                period.paymentDueDate()
        )
                : new ObligationResponse.CollectionPeriodSummary(
                obligation.getPeriodId(), null, null, null, null, null
        );
        ObligationResponse.FeeTypeSummary feeTypeSummary = feeType != null
                ? new ObligationResponse.FeeTypeSummary(feeType.id(), feeType.name())
                : new ObligationResponse.FeeTypeSummary(obligation.getFeeTypeId(), null);
        ObligationResponse.ApartmentSummary apartmentSummary =
                new ObligationResponse.ApartmentSummary(obligation.getApartmentId(), apartmentCode);

        return new ObligationResponse(
                obligation.getId(),
                periodSummary,
                feeTypeSummary,
                apartmentSummary,
                obligation.getHouseholdId(),
                obligation.getUnitPrice(),
                obligation.getQuantity(),
                obligation.getAmountDue(),
                obligation.getAmountPaid(),
                obligation.computeStatus()
        );
    }

    static NotFoundException obligationNotFound(Long id) {
        return new NotFoundException("Không tìm thấy công nợ với mã " + id);
    }
}
