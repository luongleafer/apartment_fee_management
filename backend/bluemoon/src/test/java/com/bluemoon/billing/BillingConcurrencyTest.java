package com.bluemoon.billing;

import com.bluemoon.billing.dto.CancelPaymentRequest;
import com.bluemoon.billing.dto.CreatePaymentRequest;
import com.bluemoon.billing.dto.PaymentResponse;
import com.bluemoon.billing.entity.FeeObligation;
import com.bluemoon.billing.entity.PaymentMethod;
import com.bluemoon.billing.repository.FeeObligationRepository;
import com.bluemoon.billing.repository.PaymentRepository;
import com.bluemoon.billing.service.BillingPeriodService;
import com.bluemoon.billing.service.PaymentService;
import com.bluemoon.common.exception.BusinessRuleException;
import com.bluemoon.common.exception.ConflictException;
import com.bluemoon.common.security.CurrentUser;
import com.bluemoon.fee.api.CalcMethod;
import com.bluemoon.fee.api.PeriodStatus;
import com.bluemoon.fee.api.PeriodType;
import com.bluemoon.fee.entity.CollectionPeriod;
import com.bluemoon.fee.entity.FeeType;
import com.bluemoon.identity.entity.AccountStatus;
import com.bluemoon.identity.entity.Role;
import com.bluemoon.identity.entity.UserAccount;
import com.bluemoon.residence.entity.Apartment;
import com.bluemoon.residence.entity.ApartmentStatus;
import com.bluemoon.support.TestUsers;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
class BillingConcurrencyTest {

    @Autowired
    private BillingTestSupport support;

    @Autowired
    private TestUsers testUsers;

    @Autowired
    private BillingPeriodService billingPeriodService;

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private FeeObligationRepository feeObligationRepository;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private Clock clock;

    private UserAccount admin;

    @BeforeEach
    void setUp() {
        support.cleanAll();
        admin = testUsers.create("conc_admin", Role.ADMIN, AccountStatus.ACTIVE, false);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        support.cleanAll();
    }

    @Test
    void concurrentPaymentsPreventOverpaymentAndLostUpdates() throws Exception {
        Apartment apt = support.createApartment("2001", 20, "100.00", ApartmentStatus.VACANT);
        FeeType fee = support.createFeeType("Phí dịch vụ", 10000L, CalcMethod.PER_M2, true);
        LocalDate today = LocalDate.now(clock);
        CollectionPeriod period = support.createPeriod(
                "Đợt đồng thời",
                PeriodType.MONTHLY,
                today,
                today.plusDays(10),
                today.plusDays(15),
                PeriodStatus.OPEN
        );
        support.attachFee(period, fee, 10000L);

        FeeObligation obligation = new FeeObligation();
        obligation.setPeriodId(period.getId());
        obligation.setFeeTypeId(fee.getId());
        obligation.setApartmentId(apt.getId());
        obligation.setUnitPrice(10000L);
        obligation.setQuantity(new BigDecimal("100.00"));
        obligation.setAmountDue(1000000L);
        obligation.setAmountPaid(0L);
        obligation = feeObligationRepository.save(obligation);

        Long obligationId = obligation.getId();
        CreatePaymentRequest req = new CreatePaymentRequest(
                apt.getId(), PaymentMethod.CASH, null, obligationId, period.getId(), fee.getId(), null, 700000L
        );

        // Two concurrent 700k payments against a 1M obligation: exactly one succeeds, one fails with OVERPAYMENT
        List<Object> results = runConcurrently(2, () -> asAdmin(() -> paymentService.create(req)));

        long successes = results.stream().filter(r -> r instanceof PaymentResponse).count();
        long overpayments = results.stream()
                .filter(r -> r instanceof BusinessRuleException ex && "OVERPAYMENT".equals(ex.getCode()))
                .count();

        assertEquals(1, successes, "Exactly one payment should succeed; results=" + results);
        assertEquals(1, overpayments, "Exactly one payment should fail with OVERPAYMENT; results=" + results);
        assertEquals(700000L, feeObligationRepository.findById(obligationId).orElseThrow().getAmountPaid());

        // Three concurrent 100k payments for the remaining 300k: all 3 succeed with no lost update
        CreatePaymentRequest smallReq = new CreatePaymentRequest(
                apt.getId(), PaymentMethod.TRANSFER, null, obligationId, period.getId(), fee.getId(), null, 100000L
        );
        List<Object> smallResults = runConcurrently(3, () -> asAdmin(() -> paymentService.create(smallReq)));
        long smallSuccesses = smallResults.stream().filter(r -> r instanceof PaymentResponse).count();

        assertEquals(3, smallSuccesses, "All three 100k payments should succeed; results=" + smallResults);
        assertEquals(1000000L, feeObligationRepository.findById(obligationId).orElseThrow().getAmountPaid());
        assertEquals(4, paymentRepository.count());
    }

    @Test
    void concurrentCancelsDecrementObligationOnlyOnce() throws Exception {
        Apartment apt = support.createApartment("2002", 20, "50.00", ApartmentStatus.VACANT);
        FeeType fee = support.createFeeType("Phí quản lý", 10000L, CalcMethod.PER_M2, true);
        LocalDate today = LocalDate.now(clock);
        CollectionPeriod period = support.createPeriod(
                "Đợt hủy đồng thời",
                PeriodType.MONTHLY,
                today,
                today.plusDays(10),
                today.plusDays(15),
                PeriodStatus.OPEN
        );
        support.attachFee(period, fee, 10000L);

        FeeObligation obligation = new FeeObligation();
        obligation.setPeriodId(period.getId());
        obligation.setFeeTypeId(fee.getId());
        obligation.setApartmentId(apt.getId());
        obligation.setUnitPrice(10000L);
        obligation.setQuantity(new BigDecimal("50.00"));
        obligation.setAmountDue(500000L);
        obligation.setAmountPaid(0L);
        obligation = feeObligationRepository.save(obligation);

        Long obligationId = obligation.getId();
        PaymentResponse created = asAdmin(() -> paymentService.create(new CreatePaymentRequest(
                apt.getId(), PaymentMethod.CASH, null, obligationId, period.getId(), fee.getId(), null, 500000L
        )));

        CancelPaymentRequest cancelReq = new CancelPaymentRequest("Hủy đồng thời");
        List<Object> results = runConcurrently(2, () -> asAdmin(() -> {
            paymentService.cancel(created.id(), cancelReq);
            return "OK";
        }));

        long successes = results.stream().filter("OK"::equals).count();
        long alreadyCancelled = results.stream()
                .filter(r -> r instanceof ConflictException ex && "PAYMENT_CANCELLED".equals(ex.getCode()))
                .count();

        assertEquals(1, successes, "Exactly one cancel should succeed; results=" + results);
        assertEquals(1, alreadyCancelled, "Second cancel should fail with PAYMENT_CANCELLED; results=" + results);
        assertEquals(0L, feeObligationRepository.findById(obligationId).orElseThrow().getAmountPaid());
    }

    @Test
    void concurrentPublishesSucceedOnlyOnce() throws Exception {
        support.createApartment("2003", 20, "60.00", ApartmentStatus.VACANT);
        FeeType fee = support.createFeeType("Phí dịch vụ", 8000L, CalcMethod.PER_M2, true);
        LocalDate today = LocalDate.now(clock);
        CollectionPeriod period = support.createPeriod(
                "Đợt phát hành đồng thời",
                PeriodType.MONTHLY,
                today,
                today.plusDays(10),
                today.plusDays(15),
                PeriodStatus.DRAFT
        );
        support.attachFee(period, fee, 8000L);

        Long periodId = period.getId();
        List<Object> results = runConcurrently(2, () -> billingPeriodService.publish(periodId));

        long successes = results.stream().filter(r -> !(r instanceof Throwable)).count();
        long conflicts = results.stream()
                .filter(r -> r instanceof ConflictException ex && "PERIOD_PUBLISHED".equals(ex.getCode()))
                .count();

        assertEquals(1, successes, "Exactly one publish should succeed; results=" + results);
        assertEquals(1, conflicts, "Second publish should fail with PERIOD_PUBLISHED; results=" + results);
        assertEquals(1, feeObligationRepository.count());
    }

    private <T> T asAdmin(Callable<T> action) throws Exception {
        CurrentUser principal = new CurrentUser(admin.getId(), admin.getUsername(), admin.getRole().name(), false);
        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                principal,
                null,
                List.of(new SimpleGrantedAuthority("ROLE_" + admin.getRole().name()))
        );
        SecurityContextHolder.getContext().setAuthentication(auth);
        try {
            return action.call();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private List<Object> runConcurrently(int threads, Callable<Object> task) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<Object>> futures = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                futures.add(executor.submit(() -> {
                    ready.countDown();
                    assertTrue(start.await(5, TimeUnit.SECONDS));
                    try {
                        return task.call();
                    } catch (Throwable t) {
                        return t;
                    }
                }));
            }
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();
            List<Object> results = new ArrayList<>();
            for (Future<Object> future : futures) {
                results.add(future.get(15, TimeUnit.SECONDS));
            }
            return results;
        } finally {
            executor.shutdownNow();
        }
    }
}
