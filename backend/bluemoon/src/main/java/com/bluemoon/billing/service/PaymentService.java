package com.bluemoon.billing.service;

import com.bluemoon.billing.dto.CancelPaymentRequest;
import com.bluemoon.billing.dto.CreatePaymentRequest;
import com.bluemoon.billing.dto.PaymentResponse;
import com.bluemoon.billing.entity.FeeObligation;
import com.bluemoon.billing.entity.Payment;
import com.bluemoon.billing.entity.PaymentStatus;
import com.bluemoon.billing.repository.FeeObligationRepository;
import com.bluemoon.billing.repository.PaymentRepository;
import com.bluemoon.common.exception.ApiException;
import com.bluemoon.common.exception.BusinessRuleException;
import com.bluemoon.common.exception.ConflictException;
import com.bluemoon.common.exception.NotFoundException;
import com.bluemoon.common.security.SecurityUtils;
import com.bluemoon.common.web.PageResponse;
import com.bluemoon.fee.api.CalcMethod;
import com.bluemoon.fee.api.FeeQueryService;
import com.bluemoon.fee.api.FeeTypeInfo;
import com.bluemoon.fee.api.PeriodInfo;
import com.bluemoon.fee.api.PeriodStatus;
import com.bluemoon.fee.api.PeriodType;
import com.bluemoon.identity.api.AccountQueryService;
import com.bluemoon.identity.api.AccountSummaryDTO;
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

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Records, lists, retrieves, and cancels {@link Payment} entries.
 * Protects {@link FeeObligation#getAmountPaid()} updates against concurrent requests via pessimistic write locking.
 */
@Service
public class PaymentService {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "id", "status", "note", "method", "amount", "paidAt"
    );

    private final PaymentRepository paymentRepository;
    private final FeeObligationRepository feeObligationRepository;
    private final FeeQueryService feeQueryService;
    private final ApartmentQueryService apartmentQueryService;
    private final AccountQueryService accountQueryService;
    private final Clock clock;

    public PaymentService(
            PaymentRepository paymentRepository,
            FeeObligationRepository feeObligationRepository,
            FeeQueryService feeQueryService,
            ApartmentQueryService apartmentQueryService,
            AccountQueryService accountQueryService,
            Clock clock
    ) {
        this.paymentRepository = paymentRepository;
        this.feeObligationRepository = feeObligationRepository;
        this.feeQueryService = feeQueryService;
        this.apartmentQueryService = apartmentQueryService;
        this.accountQueryService = accountQueryService;
        this.clock = clock;
    }

    @Transactional
    public PaymentResponse create(CreatePaymentRequest request) {
        Optional<Long> activeHouseholdId = apartmentQueryService.findActiveHouseholdId(request.apartmentId());
        PeriodInfo period = feeQueryService.getPeriod(request.periodId());
        FeeTypeInfo feeType = feeQueryService.getFeeType(request.feeTypeId());

        FeeObligation obligation = null;
        if (request.obligationId() != null) {
            obligation = feeObligationRepository.findByIdForUpdate(request.obligationId())
                    .orElseThrow(() -> ObligationService.obligationNotFound(request.obligationId()));
        }

        if (period.status() != PeriodStatus.OPEN) {
            throw new ConflictException(
                    "PERIOD_NOT_OPEN",
                    "Không thể nộp khoản tiền cho đợt thu chưa phát hành hoặc đã đóng."
            );
        }

        if (!feeQueryService.isFeeInPeriod(request.periodId(), request.feeTypeId())) {
            throw new ConflictException(
                    "CONFLICT_PAYMENT",
                    "Không tìm thấy loại phí ứng với đợt thu."
            );
        }

        if (obligation != null) {
            if (!obligation.getApartmentId().equals(request.apartmentId())) {
                throw new ConflictException("CONFLICT_PAYMENT", "Căn hộ không có công nợ này.");
            }
            if (!obligation.getPeriodId().equals(request.periodId())
                    || !obligation.getFeeTypeId().equals(request.feeTypeId())) {
                throw new ConflictException("CONFLICT_PAYMENT", "Xung đột dữ liệu khoản nộp");
            }
        } else if (feeType.calcMethod() != CalcMethod.VOLUNTARY) {
            obligation = feeObligationRepository
                    .findByPeriodIdAndFeeTypeIdAndApartmentIdForUpdate(
                            request.periodId(),
                            request.feeTypeId(),
                            request.apartmentId()
                    )
                    .orElseThrow(() -> new ConflictException(
                            "CONFLICT_PAYMENT",
                            "Căn hộ không có công nợ phù hợp."
                    ));
        }

        if (obligation != null) {
            if (request.amount() > obligation.remainingAmount()) {
                throw new BusinessRuleException(
                        "OVERPAYMENT",
                        "Không được nộp quá số tiền cần nộp của công nợ"
                );
            }
            obligation.setAmountPaid(obligation.getAmountPaid() + request.amount());
            feeObligationRepository.save(obligation);
        }

        Long collectorId = SecurityUtils.currentUserId();
        Payment payment = new Payment();
        payment.setObligationId(obligation != null ? obligation.getId() : null);
        payment.setPeriodId(request.periodId());
        payment.setFeeTypeId(request.feeTypeId());
        payment.setApartmentId(request.apartmentId());
        payment.setHouseholdId(activeHouseholdId.orElse(null));
        payment.setPayerName(request.payerName());
        payment.setAmount(request.amount());
        payment.setMethod(request.method());
        payment.setNote(request.note());
        payment.setPaidAt(LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS));
        payment.setCollectedBy(collectorId);
        payment.setStatus(PaymentStatus.VALID);
        payment.setCancelReason(null);

        payment = paymentRepository.save(payment);
        return buildResponse(payment, obligation, period, feeType);
    }

    @Transactional(readOnly = true)
    public PageResponse<PaymentResponse> list(
            Long periodId,
            PeriodType periodType,
            Long feeTypeId,
            CalcMethod feeTypeCalcMethod,
            LocalDateTime paidFrom,
            LocalDateTime paidTo,
            Long apartmentId,
            Pageable pageable
    ) {
        validateSort(pageable.getSort());

        Set<Long> matchingPeriodIds = null;
        if (periodType != null) {
            matchingPeriodIds = feeQueryService.findPeriodIdsByType(periodType);
            if (matchingPeriodIds.isEmpty() || (periodId != null && !matchingPeriodIds.contains(periodId))) {
                return emptyPage(pageable);
            }
        }

        Set<Long> matchingFeeTypeIds = null;
        if (feeTypeCalcMethod != null) {
            matchingFeeTypeIds = feeQueryService.findFeeTypeIdsByCalcMethod(feeTypeCalcMethod);
            if (matchingFeeTypeIds.isEmpty() || (feeTypeId != null && !matchingFeeTypeIds.contains(feeTypeId))) {
                return emptyPage(pageable);
            }
        }

        final Set<Long> effectivePeriodIds = matchingPeriodIds;
        final Set<Long> effectiveFeeTypeIds = matchingFeeTypeIds;
        Specification<Payment> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (periodId != null) {
                predicates.add(cb.equal(root.get("periodId"), periodId));
            } else if (effectivePeriodIds != null) {
                predicates.add(root.get("periodId").in(effectivePeriodIds));
            }
            if (feeTypeId != null) {
                predicates.add(cb.equal(root.get("feeTypeId"), feeTypeId));
            } else if (effectiveFeeTypeIds != null) {
                predicates.add(root.get("feeTypeId").in(effectiveFeeTypeIds));
            }
            if (paidFrom != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("paidAt"), paidFrom));
            }
            if (paidTo != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("paidAt"), paidTo));
            }
            if (apartmentId != null) {
                predicates.add(cb.equal(root.get("apartmentId"), apartmentId));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };

        Page<Payment> page = paymentRepository.findAll(spec, pageable);
        if (page.isEmpty()) {
            return new PageResponse<>(
                    List.of(),
                    page.getNumber(),
                    page.getSize(),
                    page.getTotalElements(),
                    page.getTotalPages()
            );
        }

        List<Payment> content = page.getContent();
        Set<Long> obligationIds = content.stream()
                .map(Payment::getObligationId)
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        Set<Long> periodIds = content.stream()
                .map(Payment::getPeriodId)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        Set<Long> feeTypeIds = content.stream()
                .map(Payment::getFeeTypeId)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        Set<Long> collectorIds = content.stream()
                .map(Payment::getCollectedBy)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        Set<Long> apartmentIds = content.stream()
                .map(Payment::getApartmentId)
                .collect(Collectors.toCollection(LinkedHashSet::new));

        Map<Long, FeeObligation> obligationsById = obligationIds.isEmpty()
                ? Map.of()
                : feeObligationRepository.findAllById(obligationIds).stream()
                .collect(Collectors.toMap(FeeObligation::getId, Function.identity()));
        Map<Long, PeriodInfo> periodsById = feeQueryService.getPeriods(periodIds);
        Map<Long, FeeTypeInfo> feeTypesById = feeQueryService.getFeeTypes(feeTypeIds);
        Map<Long, AccountSummaryDTO> accountsById = accountQueryService.getAccountSummaries(collectorIds);
        Map<Long, ApartmentSummaryDTO> apartmentsById = apartmentQueryService.getApartmentSummaries(apartmentIds);

        List<PaymentResponse> items = content.stream()
                .map(payment -> {
                    ApartmentSummaryDTO apartment = apartmentsById.get(payment.getApartmentId());
                    return toResponse(
                            payment,
                            payment.getObligationId() != null ? obligationsById.get(payment.getObligationId()) : null,
                            periodsById.get(payment.getPeriodId()),
                            feeTypesById.get(payment.getFeeTypeId()),
                            apartment != null ? apartment.code() : null,
                            accountsById.get(payment.getCollectedBy())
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

    @Transactional(readOnly = true)
    public PaymentResponse getById(Long id) {
        Payment payment = paymentRepository.findById(id)
                .orElseThrow(PaymentService::paymentNotFound);
        FeeObligation obligation = payment.getObligationId() != null
                ? feeObligationRepository.findById(payment.getObligationId()).orElse(null)
                : null;
        PeriodInfo period = feeQueryService.getPeriod(payment.getPeriodId());
        FeeTypeInfo feeType = feeQueryService.getFeeType(payment.getFeeTypeId());
        return buildResponse(payment, obligation, period, feeType);
    }

    @Transactional
    public void cancel(Long id, CancelPaymentRequest request) {
        Payment payment = paymentRepository.findByIdForUpdate(id)
                .orElseThrow(PaymentService::paymentNotFound);

        PeriodInfo period = feeQueryService.getPeriod(payment.getPeriodId());
        if (period.status() == PeriodStatus.CLOSED) {
            throw new ConflictException(
                    "PERIOD_CLOSED",
                    "Không thể hủy khoản nộp trong đợt thu đã chốt"
            );
        }

        if (payment.getStatus() == PaymentStatus.CANCELLED) {
            throw new ConflictException(
                    "PAYMENT_CANCELLED",
                    "Không thể hủy khoản nộp đã bị hủy"
            );
        }

        if (payment.getObligationId() != null) {
            FeeObligation obligation = feeObligationRepository.findByIdForUpdate(payment.getObligationId())
                    .orElseThrow(() -> ObligationService.obligationNotFound(payment.getObligationId()));
            obligation.setAmountPaid(obligation.getAmountPaid() - payment.getAmount());
            feeObligationRepository.save(obligation);
        }

        payment.setStatus(PaymentStatus.CANCELLED);
        payment.setCancelReason(request.reason());
        paymentRepository.save(payment);
    }

    private PaymentResponse buildResponse(
            Payment payment,
            FeeObligation obligation,
            PeriodInfo period,
            FeeTypeInfo feeType
    ) {
        ApartmentSummaryDTO apartment = apartmentQueryService
                .getApartmentSummaries(List.of(payment.getApartmentId()))
                .get(payment.getApartmentId());
        String apartmentCode = apartment != null ? apartment.code() : null;
        Map<Long, AccountSummaryDTO> accounts =
                accountQueryService.getAccountSummaries(List.of(payment.getCollectedBy()));
        return toResponse(payment, obligation, period, feeType, apartmentCode, accounts.get(payment.getCollectedBy()));
    }

    private static PaymentResponse toResponse(
            Payment payment,
            FeeObligation obligation,
            PeriodInfo period,
            FeeTypeInfo feeType,
            String apartmentCode,
            AccountSummaryDTO collector
    ) {
        PaymentResponse.ObligationSummary obligationSummary = obligation != null
                ? new PaymentResponse.ObligationSummary(
                obligation.getId(),
                obligation.getUnitPrice(),
                obligation.getQuantity(),
                obligation.getAmountDue()
        )
                : null;

        PaymentResponse.PaidFor paidFor = new PaymentResponse.PaidFor(
                obligationSummary,
                new PaymentResponse.ApartmentSummary(payment.getApartmentId(), apartmentCode),
                payment.getHouseholdId(),
                new PaymentResponse.FeeTypeSummary(
                        payment.getFeeTypeId(),
                        feeType != null ? feeType.name() : null
                ),
                new PaymentResponse.CollectionPeriodSummary(
                        payment.getPeriodId(),
                        period != null ? period.name() : null
                )
        );

        PaymentResponse.CollectedBy collectedBy = new PaymentResponse.CollectedBy(
                payment.getCollectedBy(),
                collector != null ? collector.fullName() : null
        );

        return new PaymentResponse(
                payment.getId(),
                payment.getStatus(),
                payment.getNote(),
                payment.getMethod(),
                payment.getAmount(),
                payment.getPaidAt(),
                payment.getPayerName(),
                paidFor,
                collectedBy,
                payment.getCancelReason()
        );
    }

    private static PageResponse<PaymentResponse> emptyPage(Pageable pageable) {
        return new PageResponse<>(
                List.of(),
                pageable.getPageNumber(),
                pageable.getPageSize(),
                0L,
                0
        );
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

    private static NotFoundException paymentNotFound() {
        return new NotFoundException("Không tìm thấy khoản nộp");
    }
}
