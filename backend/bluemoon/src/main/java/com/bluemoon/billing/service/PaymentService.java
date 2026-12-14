package com.bluemoon.billing.service;

import com.bluemoon.billing.dto.CancelPaymentRequest;
import com.bluemoon.billing.dto.CreatePaymentRequest;
import com.bluemoon.billing.dto.PaymentResponse;
import com.bluemoon.billing.entity.FeeObligation;
import com.bluemoon.billing.entity.Payment;
import com.bluemoon.billing.entity.PaymentStatus;
import com.bluemoon.billing.repository.FeeObligationRepository;
import com.bluemoon.billing.repository.PaymentRepository;
import com.bluemoon.common.exception.BusinessRuleException;
import com.bluemoon.common.exception.ConflictException;
import com.bluemoon.common.exception.NotFoundException;
import com.bluemoon.common.security.SecurityUtils;
import com.bluemoon.fee.api.CalcMethod;
import com.bluemoon.fee.api.FeeQueryService;
import com.bluemoon.fee.api.FeeTypeInfo;
import com.bluemoon.fee.api.PeriodInfo;
import com.bluemoon.fee.api.PeriodStatus;
import com.bluemoon.identity.api.AccountQueryService;
import com.bluemoon.identity.api.AccountSummaryDTO;
import com.bluemoon.residence.api.ApartmentQueryService;
import com.bluemoon.residence.api.BillingApartmentDTO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Records, retrieves, and cancels {@link Payment} entries.
 * Protects {@link FeeObligation#getAmountPaid()} updates against concurrent requests via pessimistic write locking.
 */
@Service
public class PaymentService {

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
        String apartmentCode = resolveApartmentCode(payment.getApartmentId());
        Map<Long, AccountSummaryDTO> accounts =
                accountQueryService.getAccountSummaries(List.of(payment.getCollectedBy()));
        AccountSummaryDTO collector = accounts.get(payment.getCollectedBy());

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
                new PaymentResponse.FeeTypeSummary(feeType.id(), feeType.name()),
                new PaymentResponse.CollectionPeriodSummary(period.id(), period.name())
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

    private String resolveApartmentCode(Long apartmentId) {
        // TODO: replace with a single/batch apartment lookup once residence/api/ exposes it
        // (see docs/knowledge-base/modules/billing.md).
        return apartmentQueryService.getApartmentsForBilling().stream()
                .filter(apt -> apt.apartmentId().equals(apartmentId))
                .map(BillingApartmentDTO::apartmentCode)
                .findFirst()
                .orElse(null);
    }

    private static NotFoundException paymentNotFound() {
        return new NotFoundException("Không tìm thấy khoản nộp");
    }
}
