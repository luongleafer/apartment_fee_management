package com.bluemoon.fee.service;

import com.bluemoon.common.exception.ApiException;
import com.bluemoon.common.exception.BusinessRuleException;
import com.bluemoon.common.exception.ConflictException;
import com.bluemoon.common.exception.NotFoundException;
import com.bluemoon.common.web.PageResponse;
import com.bluemoon.fee.api.PeriodStatus;
import com.bluemoon.fee.api.PeriodType;
import com.bluemoon.fee.dto.AddPeriodFeesRequest;
import com.bluemoon.fee.dto.CollectionPeriodResponse;
import com.bluemoon.fee.dto.CreateCollectionPeriodRequest;
import com.bluemoon.fee.dto.PeriodFeeItemRequest;
import com.bluemoon.fee.dto.PeriodFeeResponse;
import com.bluemoon.fee.dto.UpdateCollectionPeriodRequest;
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
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Manages {@link CollectionPeriod} records and their attached {@link PeriodFee} entries.
 * {@code CLOSED} periods are read-only; fee lists can only be modified while a period is in {@code DRAFT};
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
                .orElseThrow(() -> new NotFoundException("Không tìm thấy đợt thu"));
        return toResponse(period);
    }

    @Transactional(readOnly = true)
    public List<PeriodFeeResponse> getFees(Long periodId) {
        if (!collectionPeriodRepository.existsById(periodId)) {
            throw new NotFoundException("Không tìm thấy đợt thu");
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
                .orElseThrow(() -> new NotFoundException("Không tìm thấy đợt thu"));

        if (period.getStatus() == PeriodStatus.CLOSED) {
            throw new ConflictException("PERIOD_CLOSED", "Đợt thu đã đóng, không thể chỉnh sửa");
        }
        if (request.status() != null) {
            throw new BusinessRuleException(
                    "PERIOD_STATUS_NOT_EDITABLE",
                    "Không thể thay đổi trạng thái đợt thu trực tiếp"
            );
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
    public List<PeriodFeeResponse> addFees(Long periodId, AddPeriodFeesRequest request) {
        CollectionPeriod period = collectionPeriodRepository.findById(periodId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy đợt thu phí với mã " + periodId));

        if (period.getStatus() != PeriodStatus.DRAFT) {
            throw new ConflictException(
                    "PERIOD_PUBLISHED",
                    "Không thể chỉnh sửa đợt thu phí đã phát hành hoặc đã đóng"
            );
        }

        Map<Long, PeriodFeeItemRequest> requestedByFeeTypeId = new LinkedHashMap<>();
        for (PeriodFeeItemRequest item : request.fees()) {
            requestedByFeeTypeId.putIfAbsent(item.feeTypeId(), item);
        }

        Map<Long, FeeType> feeTypesById = feeTypeRepository.findAllById(requestedByFeeTypeId.keySet()).stream()
                .collect(Collectors.toMap(FeeType::getId, Function.identity()));

        for (Long feeTypeId : requestedByFeeTypeId.keySet()) {
            if (!feeTypesById.containsKey(feeTypeId)) {
                throw new NotFoundException("Không tìm thấy loại phí với mã " + feeTypeId);
            }
        }

        Set<Long> existingFeeTypeIds = periodFeeRepository.findAllByPeriodIdWithFeeType(periodId).stream()
                .map(pf -> pf.getId().getFeeTypeId())
                .collect(Collectors.toSet());

        List<PeriodFee> toInsert = new ArrayList<>();
        for (Map.Entry<Long, PeriodFeeItemRequest> entry : requestedByFeeTypeId.entrySet()) {
            Long feeTypeId = entry.getKey();
            if (existingFeeTypeIds.contains(feeTypeId)) {
                continue;
            }
            FeeType feeType = feeTypesById.get(feeTypeId);
            if (!feeType.isActive()) {
                throw new BusinessRuleException(
                        "INACTIVE_FEE_TYPE",
                        "Không thể thêm loại phí với mã " + feeTypeId + " do đã ngừng thu"
                );
            }
            long effectivePrice = entry.getValue().overrideUnitPrice() != null
                    ? entry.getValue().overrideUnitPrice()
                    : feeType.getUnitPrice();
            toInsert.add(new PeriodFee(period, feeType, effectivePrice));
        }

        if (!toInsert.isEmpty()) {
            periodFeeRepository.saveAll(toInsert);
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
}
