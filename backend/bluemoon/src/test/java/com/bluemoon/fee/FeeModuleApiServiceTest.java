package com.bluemoon.fee;

import com.bluemoon.common.exception.ConflictException;
import com.bluemoon.common.exception.NotFoundException;
import com.bluemoon.fee.api.CalcMethod;
import com.bluemoon.fee.api.FeeQueryService;
import com.bluemoon.fee.api.PeriodFeeInfo;
import com.bluemoon.fee.api.PeriodInfo;
import com.bluemoon.fee.api.PeriodLifecycleService;
import com.bluemoon.fee.api.PeriodStatus;
import com.bluemoon.fee.api.PeriodType;
import com.bluemoon.fee.entity.CollectionPeriod;
import com.bluemoon.fee.entity.FeeType;
import com.bluemoon.fee.entity.PeriodFee;
import com.bluemoon.fee.repository.CollectionPeriodRepository;
import com.bluemoon.fee.repository.FeeTypeRepository;
import com.bluemoon.fee.repository.PeriodFeeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
class FeeModuleApiServiceTest {

    @Autowired
    private FeeQueryService feeQueryService;

    @Autowired
    private PeriodLifecycleService periodLifecycleService;

    @Autowired
    private PeriodFeeRepository periodFeeRepository;

    @Autowired
    private CollectionPeriodRepository collectionPeriodRepository;

    @Autowired
    private FeeTypeRepository feeTypeRepository;

    @BeforeEach
    void setUp() {
        periodFeeRepository.deleteAll();
        collectionPeriodRepository.deleteAll();
        feeTypeRepository.deleteAll();
    }

    @Test
    void lifecycleTransitionsAndQueriesWorkAcrossModuleBoundary() {
        FeeType feeType = new FeeType();
        feeType.setName("Phí dịch vụ");
        feeType.setUnitPrice(10000L);
        feeType.setCalcMethod(CalcMethod.PER_M2);
        feeType.setActive(true);
        feeType = feeTypeRepository.save(feeType);

        CollectionPeriod period = new CollectionPeriod();
        period.setName("Tháng 12/2026");
        period.setType(PeriodType.MONTHLY);
        period.setStartDate(LocalDate.of(2026, 12, 1));
        period.setEndDate(LocalDate.of(2026, 12, 31));
        period.setPaymentDueDate(LocalDate.of(2027, 1, 10));
        period.setStatus(PeriodStatus.DRAFT);
        period = collectionPeriodRepository.save(period);

        periodFeeRepository.save(new PeriodFee(period, feeType, 11500L));

        assertTrue(feeQueryService.isFeeInPeriod(period.getId(), feeType.getId()));
        assertFalse(feeQueryService.isFeeInPeriod(period.getId(), 99999L));

        List<PeriodFeeInfo> periodFees = feeQueryService.getPeriodFees(period.getId());
        assertEquals(1, periodFees.size());
        assertEquals(10000L, periodFees.get(0).defaultUnitPrice());
        assertEquals(11500L, periodFees.get(0).overrideUnitPrice());

        Long periodId = period.getId();

        // Cannot close a DRAFT period
        ConflictException closeDraft = assertThrows(ConflictException.class,
                                                    () -> periodLifecycleService.closePeriod(periodId));
        assertEquals("UNPUBLISHED_PERIOD", closeDraft.getCode());

        // DRAFT -> OPEN
        PeriodInfo opened = periodLifecycleService.openPeriod(periodId);
        assertEquals(PeriodStatus.OPEN, opened.status());

        // Cannot open twice
        ConflictException reopen = assertThrows(ConflictException.class,
                                                () -> periodLifecycleService.openPeriod(periodId));
        assertEquals("PERIOD_PUBLISHED", reopen.getCode());

        // OPEN -> CLOSED
        PeriodInfo closed = periodLifecycleService.closePeriod(periodId);
        assertEquals(PeriodStatus.CLOSED, closed.status());

        // Cannot open or close a CLOSED period
        ConflictException openClosed = assertThrows(ConflictException.class,
                                                    () -> periodLifecycleService.openPeriod(periodId));
        assertEquals("PERIOD_PUBLISHED", openClosed.getCode());

        ConflictException reclose = assertThrows(ConflictException.class,
                                                 () -> periodLifecycleService.closePeriod(periodId));
        assertEquals("PERIOD_CLOSED", reclose.getCode());

        assertThrows(NotFoundException.class, () -> feeQueryService.getPeriod(99999L));
        assertThrows(NotFoundException.class, () -> feeQueryService.getFeeType(99999L));
    }
}
