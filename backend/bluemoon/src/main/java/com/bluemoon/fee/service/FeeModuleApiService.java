package com.bluemoon.fee.service;

import com.bluemoon.common.exception.ConflictException;
import com.bluemoon.fee.api.CalcMethod;
import com.bluemoon.fee.api.FeeQueryService;
import com.bluemoon.fee.api.FeeTypeInfo;
import com.bluemoon.fee.api.PeriodFeeInfo;
import com.bluemoon.fee.api.PeriodInfo;
import com.bluemoon.fee.api.PeriodLifecycleService;
import com.bluemoon.fee.api.PeriodStatus;
import com.bluemoon.fee.api.PeriodType;
import com.bluemoon.fee.entity.CollectionPeriod;
import com.bluemoon.fee.entity.FeeType;
import com.bluemoon.fee.entity.PeriodFee;
import com.bluemoon.fee.entity.PeriodFeeId;
import com.bluemoon.fee.repository.CollectionPeriodRepository;
import com.bluemoon.fee.repository.FeeTypeRepository;
import com.bluemoon.fee.repository.PeriodFeeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Implements the cross-module {@link FeeQueryService} and {@link PeriodLifecycleService} contracts
 * consumed by {@code billing} and {@code reporting}.
 */
@Service
public class FeeModuleApiService implements FeeQueryService, PeriodLifecycleService {

    private final FeeTypeRepository feeTypeRepository;
    private final CollectionPeriodRepository collectionPeriodRepository;
    private final PeriodFeeRepository periodFeeRepository;

    public FeeModuleApiService(
            FeeTypeRepository feeTypeRepository,
            CollectionPeriodRepository collectionPeriodRepository,
            PeriodFeeRepository periodFeeRepository
    ) {
        this.feeTypeRepository = feeTypeRepository;
        this.collectionPeriodRepository = collectionPeriodRepository;
        this.periodFeeRepository = periodFeeRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public FeeTypeInfo getFeeType(Long feeTypeId) {
        FeeType feeType = feeTypeRepository.findById(feeTypeId)
                .orElseThrow(() -> FeeTypeService.feeTypeNotFound(feeTypeId));
        return toFeeTypeInfo(feeType);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, FeeTypeInfo> getFeeTypes(Collection<Long> feeTypeIds) {
        Set<Long> uniqueIds = filterNonNullIds(feeTypeIds);
        if (uniqueIds.isEmpty()) {
            return Map.of();
        }
        return feeTypeRepository.findAllById(uniqueIds).stream()
                .map(FeeModuleApiService::toFeeTypeInfo)
                .collect(Collectors.toMap(FeeTypeInfo::id, Function.identity()));
    }

    @Override
    @Transactional(readOnly = true)
    public Set<Long> findFeeTypeIdsByCalcMethod(CalcMethod calcMethod) {
        if (calcMethod == null) {
            return Set.of();
        }
        return new LinkedHashSet<>(feeTypeRepository.findIdsByCalcMethod(calcMethod));
    }

    @Override
    @Transactional(readOnly = true)
    public PeriodInfo getPeriod(Long periodId) {
        CollectionPeriod period = collectionPeriodRepository.findById(periodId)
                .orElseThrow(() -> CollectionPeriodService.periodNotFound(periodId));
        return toPeriodInfo(period);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, PeriodInfo> getPeriods(Collection<Long> periodIds) {
        Set<Long> uniqueIds = filterNonNullIds(periodIds);
        if (uniqueIds.isEmpty()) {
            return Map.of();
        }
        return collectionPeriodRepository.findAllById(uniqueIds).stream()
                .map(FeeModuleApiService::toPeriodInfo)
                .collect(Collectors.toMap(PeriodInfo::id, Function.identity()));
    }

    @Override
    @Transactional(readOnly = true)
    public Set<Long> findPeriodIdsByType(PeriodType type) {
        if (type == null) {
            return Set.of();
        }
        return new LinkedHashSet<>(collectionPeriodRepository.findIdsByType(type));
    }

    @Override
    @Transactional(readOnly = true)
    public List<PeriodFeeInfo> getPeriodFees(Long periodId) {
        if (!collectionPeriodRepository.existsById(periodId)) {
            throw CollectionPeriodService.periodNotFound(periodId);
        }
        return periodFeeRepository.findAllByPeriodIdWithFeeType(periodId).stream()
                .map(FeeModuleApiService::toPeriodFeeInfo)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isFeeInPeriod(Long periodId, Long feeTypeId) {
        return periodFeeRepository.existsById(new PeriodFeeId(periodId, feeTypeId));
    }

    @Override
    @Transactional
    public PeriodInfo lockPeriod(Long periodId) {
        CollectionPeriod period = collectionPeriodRepository.findByIdForUpdate(periodId)
                .orElseThrow(() -> CollectionPeriodService.periodNotFound(periodId));
        return toPeriodInfo(period);
    }

    @Override
    @Transactional
    public PeriodInfo openPeriod(Long periodId) {
        CollectionPeriod period = collectionPeriodRepository.findByIdForUpdate(periodId)
                .orElseThrow(() -> CollectionPeriodService.periodNotFound(periodId));
        if (period.getStatus() != PeriodStatus.DRAFT) {
            throw new ConflictException("PERIOD_PUBLISHED", "Không thể phát hành đợt thu đã phát hành hoặc đã đóng");
        }
        period.setStatus(PeriodStatus.OPEN);
        return toPeriodInfo(collectionPeriodRepository.save(period));
    }

    @Override
    @Transactional
    public PeriodInfo closePeriod(Long periodId) {
        CollectionPeriod period = collectionPeriodRepository.findByIdForUpdate(periodId)
                .orElseThrow(() -> CollectionPeriodService.periodNotFound(periodId));
        switch (period.getStatus()) {
            case DRAFT -> throw new ConflictException("UNPUBLISHED_PERIOD", "Không thể đóng đợt thu chưa phát hành");
            case OPEN -> period.setStatus(PeriodStatus.CLOSED);
            case CLOSED -> throw new ConflictException("PERIOD_CLOSED", "Đợt thu đã được đóng");
        }
        return toPeriodInfo(collectionPeriodRepository.save(period));
    }

    private static Set<Long> filterNonNullIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Set.of();
        }
        return ids.stream()
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private static FeeTypeInfo toFeeTypeInfo(FeeType feeType) {
        return new FeeTypeInfo(
                feeType.getId(),
                feeType.getName(),
                feeType.getUnitPrice(),
                feeType.getCalcMethod(),
                feeType.isActive()
        );
    }

    private static PeriodInfo toPeriodInfo(CollectionPeriod period) {
        return new PeriodInfo(
                period.getId(),
                period.getName(),
                period.getType(),
                period.getStartDate(),
                period.getEndDate(),
                period.getPaymentDueDate(),
                period.getStatus()
        );
    }

    private static PeriodFeeInfo toPeriodFeeInfo(PeriodFee periodFee) {
        FeeType feeType = periodFee.getFeeType();
        return new PeriodFeeInfo(
                periodFee.getId().getPeriodId(),
                feeType.getId(),
                feeType.getName(),
                feeType.getCalcMethod(),
                feeType.getUnitPrice(),
                periodFee.getUnitPriceOverride(),
                feeType.isActive()
        );
    }
}
