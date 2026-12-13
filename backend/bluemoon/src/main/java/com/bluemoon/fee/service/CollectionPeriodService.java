package com.bluemoon.fee.service;

import com.bluemoon.common.exception.ApiException;
import com.bluemoon.common.exception.BusinessRuleException;
import com.bluemoon.common.exception.ConflictException;
import com.bluemoon.common.exception.NotFoundException;
import com.bluemoon.common.web.PageResponse;
import com.bluemoon.fee.api.PeriodStatus;
import com.bluemoon.fee.api.PeriodType;
import com.bluemoon.fee.dto.CollectionPeriodResponse;
import com.bluemoon.fee.dto.CreateCollectionPeriodRequest;
import com.bluemoon.fee.dto.PeriodFeeAction;
import com.bluemoon.fee.dto.PeriodFeeItemRequest;
import com.bluemoon.fee.dto.PeriodFeeResponse;
import com.bluemoon.fee.dto.UpdateCollectionPeriodRequest;
import com.bluemoon.fee.dto.UpdatePeriodFeesRequest;
import com.bluemoon.fee.entity.CollectionPeriod;
import com.bluemoon.fee.entity.FeeType;
import com.bluemoon.fee.entity.PeriodFee;
import com.bluemoon.fee.repository.CollectionPeriodRepository;
import com.bluemoon.fee.repository.FeeTypeRepository;
import com.bluemoon.fee.repository.PeriodFeeRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Manages {@link CollectionPeriod} records and their attached {@link PeriodFee} entries.
 * {@code CLOSED} periods are read-only; {@code OPEN} periods only allow editing {@code name} and
 * {@code paymentDueDate}; fee lists can only be modified while a period is in {@code DRAFT};
 * lifecycle status changes are delegated to {@code billing} via {@code PeriodLifecycleService}.
 */
@Service
public class CollectionPeriodService {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "id", "name", "type", "startDate", "endDate", "paymentDueDate", "status"
    );

    private final CollectionPeriodRepository collectionPeriodRepository;
    private final FeeTypeRepository feeTypeRepository;
    private final PeriodFeeRepository periodFeeRepository;

    public CollectionPeriodService(
            CollectionPeriodRepository collectionPeriodRepository,
            FeeTypeRepository feeTypeRepository,
            PeriodFeeRepository periodFeeRepository
    ) {
        this.collectionPeriodRepository = collectionPeriodRepository;
        this.feeTypeRepository = feeTypeRepository;
        this.periodFeeRepository = periodFeeRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<CollectionPeriodResponse> list(
            PeriodType type,
            PeriodStatus status,
            Pageable pageable
    ) {
        validateSort(pageable.getSort());
        Specification<CollectionPeriod> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (type != null) {
                predicates.add(cb.equal(root.get("type"), type));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };

        Page<CollectionPeriod> page = collectionPeriodRepository.findAll(spec, pageable);
        return PageResponse.of(page, CollectionPeriodService::toResponse);
    }

    @Transactional(readOnly = true)
    public CollectionPeriodResponse getById(Long id) {
        CollectionPeriod period = collectionPeriodRepository.findById(id)
                .orElseThrow(() -> periodNotFound(id));
        return toResponse(period);
    }

    @Transactional(readOnly = true)
    public List<PeriodFeeResponse> getFees(Long periodId) {
        if (!collectionPeriodRepository.existsById(periodId)) {
            throw periodNotFound(periodId);
        }
        return periodFeeRepository.findAllByPeriodIdWithFeeType(periodId).stream()
                .map(CollectionPeriodService::toPeriodFeeResponse)
                .toList();
    }

    @Transactional
    public CollectionPeriodResponse create(CreateCollectionPeriodRequest request) {
        validateDates(request.startDate(), request.endDate(), request.paymentDueDate());

        CollectionPeriod period = new CollectionPeriod();
        period.setName(request.name().trim());
        period.setType(request.type());
        period.setStartDate(request.startDate());
        period.setEndDate(request.endDate());
        period.setPaymentDueDate(request.paymentDueDate());
        period.setStatus(PeriodStatus.DRAFT);

        return toResponse(collectionPeriodRepository.save(period));
    }

    @Transactional
    public CollectionPeriodResponse update(Long id, UpdateCollectionPeriodRequest request) {
        CollectionPeriod period = collectionPeriodRepository.findById(id)
                .orElseThrow(() -> periodNotFound(id));

        if (period.getStatus() == PeriodStatus.CLOSED) {
            throw new ConflictException("PERIOD_CLOSED", "Đợt thu đã đóng, không thể chỉnh sửa");
        }

        if (period.getStatus() == PeriodStatus.OPEN) {
            boolean modifyingType = request.type() != null && request.type() != period.getType();
            boolean modifyingStartDate = request.startDate() != null
                    && !request.startDate().equals(period.getStartDate());
            boolean modifyingEndDate = request.endDate() != null
                    && !request.endDate().equals(period.getEndDate());
            if (modifyingType || modifyingStartDate || modifyingEndDate) {
                throw new BusinessRuleException(
                        "UNMODIFIABLE_FIELD",
                        "Không thể chỉnh sửa thuộc tính đợt thu"
                );
            }
        }

        LocalDate newStartDate = request.startDate() != null ? request.startDate() : period.getStartDate();
        LocalDate newEndDate = request.endDate() != null ? request.endDate() : period.getEndDate();
        LocalDate newPaymentDueDate = request.paymentDueDate() != null
                ? request.paymentDueDate()
                : period.getPaymentDueDate();
        validateDates(newStartDate, newEndDate, newPaymentDueDate);

        if (request.name() != null) {
            period.setName(request.name().trim());
        }
        if (request.type() != null) {
            period.setType(request.type());
        }
        period.setStartDate(newStartDate);
        period.setEndDate(newEndDate);
        period.setPaymentDueDate(newPaymentDueDate);

        return toResponse(collectionPeriodRepository.save(period));
    }

    @Transactional
    public List<PeriodFeeResponse> updateFees(Long periodId, UpdatePeriodFeesRequest request) {
        CollectionPeriod period = collectionPeriodRepository.findById(periodId)
                .orElseThrow(() -> periodNotFound(periodId));

        if (period.getStatus() != PeriodStatus.DRAFT) {
            throw new ConflictException(
                    "PERIOD_PUBLISHED",
                    "Không thể chỉnh sửa đợt thu phí đã phát hành hoặc đã đóng"
            );
        }

        Set<Long> requestedFeeTypeIds = new LinkedHashSet<>();
        for (PeriodFeeItemRequest item : request.fees()) {
            requestedFeeTypeIds.add(item.feeTypeId());
        }

        Map<Long, FeeType> feeTypesById = feeTypeRepository.findAllById(requestedFeeTypeIds).stream()
                .collect(Collectors.toMap(FeeType::getId, Function.identity()));

        for (Long feeTypeId : requestedFeeTypeIds) {
            if (!feeTypesById.containsKey(feeTypeId)) {
                throw FeeTypeService.feeTypeNotFound(feeTypeId);
            }
        }

        Map<Long, PeriodFee> existingByFeeTypeId = new LinkedHashMap<>();
        Map<Long, Long> desiredPrices = new LinkedHashMap<>();
        for (PeriodFee pf : periodFeeRepository.findAllByPeriodIdWithFeeType(periodId)) {
            Long feeTypeId = pf.getId().getFeeTypeId();
            existingByFeeTypeId.put(feeTypeId, pf);
            desiredPrices.put(feeTypeId, pf.getUnitPriceOverride());
        }

        for (PeriodFeeItemRequest item : request.fees()) {
            Long feeTypeId = item.feeTypeId();
            if (item.effectiveAction() == PeriodFeeAction.DELETE) {
                desiredPrices.remove(feeTypeId);
                continue;
            }

            if (desiredPrices.containsKey(feeTypeId)) {
                if (item.overrideUnitPrice() != null) {
                    desiredPrices.put(feeTypeId, item.overrideUnitPrice());
                }
            } else {
                FeeType feeType = feeTypesById.get(feeTypeId);
                if (!feeType.isActive()) {
                    throw new BusinessRuleException(
                            "INACTIVE_FEE_TYPE",
                            "Không thể thêm loại phí với mã " + feeTypeId + " do đã ngừng thu"
                    );
                }
                long effectivePrice = item.overrideUnitPrice() != null
                        ? item.overrideUnitPrice()
                        : feeType.getUnitPrice();
                desiredPrices.put(feeTypeId, effectivePrice);
            }
        }

        List<PeriodFee> toDelete = new ArrayList<>();
        List<PeriodFee> toSave = new ArrayList<>();

        for (Map.Entry<Long, PeriodFee> entry : existingByFeeTypeId.entrySet()) {
            Long feeTypeId = entry.getKey();
            PeriodFee existing = entry.getValue();
            if (!desiredPrices.containsKey(feeTypeId)) {
                toDelete.add(existing);
            } else {
                long desiredPrice = desiredPrices.get(feeTypeId);
                if (existing.getUnitPriceOverride() != desiredPrice) {
                    existing.setUnitPriceOverride(desiredPrice);
                    toSave.add(existing);
                }
            }
        }

        for (Map.Entry<Long, Long> entry : desiredPrices.entrySet()) {
            Long feeTypeId = entry.getKey();
            if (!existingByFeeTypeId.containsKey(feeTypeId)) {
                toSave.add(new PeriodFee(period, feeTypesById.get(feeTypeId), entry.getValue()));
            }
        }

        if (!toDelete.isEmpty()) {
            periodFeeRepository.deleteAll(toDelete);
            periodFeeRepository.flush();
        }
        if (!toSave.isEmpty()) {
            periodFeeRepository.saveAll(toSave);
        }

        return periodFeeRepository.findAllByPeriodIdWithFeeType(periodId).stream()
                .map(CollectionPeriodService::toPeriodFeeResponse)
                .toList();
    }

    private static void validateDates(LocalDate startDate, LocalDate endDate, LocalDate paymentDueDate) {
        if (!endDate.isAfter(startDate)) {
            throw new BusinessRuleException(
                    "INVALID_DATE_RANGE",
                    "Ngày kết thúc đợt thu phải sau ngày bắt đầu đợt thu"
            );
        }
        if (paymentDueDate.isBefore(endDate)) {
            throw new BusinessRuleException(
                    "INVALID_DUE_DATE",
                    "Hạn nộp phí phải ở sau hoặc trùng với ngày kết thúc đợt thu"
            );
        }
    }

    private static void validateSort(Sort sort) {
        for (Sort.Order order : sort) {
            if (!ALLOWED_SORT_FIELDS.contains(order.getProperty())) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "VALIDATION_ERROR",
                        "Trường sắp xếp không hợp lệ: " + order.getProperty()
                );
            }
        }
    }

    private static CollectionPeriodResponse toResponse(CollectionPeriod period) {
        return new CollectionPeriodResponse(
                period.getId(),
                period.getName(),
                period.getType(),
                period.getStartDate(),
                period.getEndDate(),
                period.getPaymentDueDate(),
                period.getStatus()
        );
    }

    private static PeriodFeeResponse toPeriodFeeResponse(PeriodFee periodFee) {
        FeeType feeType = periodFee.getFeeType();
        return new PeriodFeeResponse(
                feeType.getId(),
                feeType.getName(),
                periodFee.getUnitPriceOverride(),
                feeType.getCalcMethod(),
                feeType.isActive()
        );
    }

    private static NotFoundException periodNotFound(Long id) {
        return new NotFoundException("Không tìm thấy đợt thu phí với mã " + id.toString());
    }

}
