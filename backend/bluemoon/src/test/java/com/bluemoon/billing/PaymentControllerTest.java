package com.bluemoon.billing;

import com.bluemoon.billing.entity.FeeObligation;
import com.bluemoon.billing.entity.ObligationStatus;
import com.bluemoon.billing.entity.Payment;
import com.bluemoon.billing.entity.PaymentStatus;
import com.bluemoon.billing.repository.FeeObligationRepository;
import com.bluemoon.billing.repository.PaymentRepository;
import com.bluemoon.fee.api.CalcMethod;
import com.bluemoon.fee.api.PeriodStatus;
import com.bluemoon.fee.api.PeriodType;
import com.bluemoon.fee.entity.CollectionPeriod;
import com.bluemoon.fee.entity.FeeType;
import com.bluemoon.fee.repository.CollectionPeriodRepository;
import com.bluemoon.identity.entity.AccountStatus;
import com.bluemoon.identity.entity.Role;
import com.bluemoon.identity.entity.UserAccount;
import com.bluemoon.identity.repository.UserAccountRepository;
import com.bluemoon.residence.entity.Apartment;
import com.bluemoon.residence.entity.ApartmentStatus;
import com.bluemoon.residence.entity.Household;
import com.bluemoon.support.TestUsers;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PaymentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private BillingTestSupport support;

    @Autowired
    private TestUsers testUsers;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private CollectionPeriodRepository collectionPeriodRepository;

    @Autowired
    private FeeObligationRepository feeObligationRepository;

    @Autowired
    private PaymentRepository paymentRepository;

    private UserAccount admin;
    private UserAccount accountant;
    private String adminToken;
    private String accountantToken;
    private String staffToken;

    private Apartment apt1;
    private Apartment aptVacant;
    private Household hh1;
    private CollectionPeriod openPeriod;
    private CollectionPeriod draftPeriod;
    private CollectionPeriod closedPeriod;
    private FeeType serviceFee;
    private FeeType voluntaryFee;
    private FeeType unattachedFee;
    private FeeObligation ob1;
    private FeeObligation obVacant;

    @BeforeEach
    void setUp() {
        support.cleanAll();

        admin = testUsers.create("pay_admin", Role.ADMIN, AccountStatus.ACTIVE, false);
        accountant = testUsers.create("pay_accountant", Role.ACCOUNTANT, AccountStatus.ACTIVE, false);
        UserAccount staff = testUsers.create("pay_staff", Role.STAFF, AccountStatus.ACTIVE, false);

        adminToken = testUsers.tokenFor(admin);
        accountantToken = testUsers.tokenFor(accountant);
        staffToken = testUsers.tokenFor(staff);

        apt1 = support.createApartment("1501", 15, "75.00", ApartmentStatus.OCCUPIED);
        hh1 = support.createHousehold(apt1, LocalDate.of(2025, 1, 1), null);
        aptVacant = support.createApartment("1502", 15, "80.00", ApartmentStatus.VACANT);

        serviceFee = support.createFeeType("Phí dịch vụ", 10000L, CalcMethod.PER_M2, true);
        voluntaryFee = support.createFeeType("Quỹ từ thiện", 0L, CalcMethod.VOLUNTARY, true);
        unattachedFee = support.createFeeType("Phí chưa gắn", 5000L, CalcMethod.PER_M2, true);

        openPeriod = support.createPeriod(
                "Tháng 12/2026",
                PeriodType.MONTHLY,
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 31),
                LocalDate.of(2027, 1, 10),
                PeriodStatus.OPEN
        );
        draftPeriod = support.createPeriod(
                "Tháng 01/2027",
                PeriodType.MONTHLY,
                LocalDate.of(2027, 1, 1),
                LocalDate.of(2027, 1, 31),
                LocalDate.of(2027, 2, 10),
                PeriodStatus.DRAFT
        );
        closedPeriod = support.createPeriod(
                "Tháng 11/2026",
                PeriodType.MONTHLY,
                LocalDate.of(2026, 11, 1),
                LocalDate.of(2026, 11, 30),
                LocalDate.of(2026, 12, 10),
                PeriodStatus.CLOSED
        );

        support.attachFee(openPeriod, serviceFee, 10000L);
        support.attachFee(openPeriod, voluntaryFee, 0L);
        support.attachFee(draftPeriod, serviceFee, 10000L);
        support.attachFee(closedPeriod, serviceFee, 10000L);

        ob1 = saveObligation(openPeriod, serviceFee, apt1, hh1, 10000L, "75.00", 750000L);
        obVacant = saveObligation(openPeriod, serviceFee, aptVacant, null, 10000L, "80.00", 800000L);
    }

    @AfterEach
    void tearDown() {
        support.cleanAll();
    }

    @Test
    void createPartialAndFullMandatoryPaymentsAndLookupAutoResolvedObligation() throws Exception {
        // 1. Partial payment with explicit obligationId
        mockMvc.perform(post("/api/payments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "apartmentId": %d,
                                  "method": "CASH",
                                  "note": "  Đóng đợt 1  ",
                                  "obligationId": %d,
                                  "periodId": %d,
                                  "feeTypeId": %d,
                                  "payerName": "  Nguyễn Văn A  ",
                                  "amount": 300000
                                }
                                """.formatted(apt1.getId(), ob1.getId(), openPeriod.getId(), serviceFee.getId())))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, endsWith("/api/payments/" + paymentRepository.findAll().get(0).getId())))
                .andExpect(jsonPath("$.status").value("VALID"))
                .andExpect(jsonPath("$.method").value("CASH"))
                .andExpect(jsonPath("$.note").value("Đóng đợt 1"))
                .andExpect(jsonPath("$.payerName").value("Nguyễn Văn A"))
                .andExpect(jsonPath("$.amount").value(300000))
                .andExpect(jsonPath("$.paidFor.obligation.id").value(ob1.getId()))
                .andExpect(jsonPath("$.paidFor.obligation.unitPrice").value(10000))
                .andExpect(jsonPath("$.paidFor.obligation.quantity").value(75.0))
                .andExpect(jsonPath("$.paidFor.obligation.amountDue").value(750000))
                .andExpect(jsonPath("$.paidFor.apartment.id").value(apt1.getId()))
                .andExpect(jsonPath("$.paidFor.apartment.code").value("1501"))
                .andExpect(jsonPath("$.paidFor.householdId").value(hh1.getId()))
                .andExpect(jsonPath("$.paidFor.feeType.id").value(serviceFee.getId()))
                .andExpect(jsonPath("$.paidFor.feeType.name").value("Phí dịch vụ"))
                .andExpect(jsonPath("$.paidFor.collectionPeriod.id").value(openPeriod.getId()))
                .andExpect(jsonPath("$.paidFor.collectionPeriod.name").value("Tháng 12/2026"))
                .andExpect(jsonPath("$.collectedBy.id").value(accountant.getId()))
                .andExpect(jsonPath("$.collectedBy.fullName").value("User pay_accountant"))
                .andExpect(jsonPath("$.cancelReason").value(nullValue()));

        FeeObligation afterPartial = feeObligationRepository.findById(ob1.getId()).orElseThrow();
        assertEquals(300000L, afterPartial.getAmountPaid());
        assertEquals(ObligationStatus.PARTIAL, afterPartial.computeStatus());

        // 2. Remaining payment WITHOUT obligationId -> auto-resolves obligation
        mockMvc.perform(post("/api/payments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "apartmentId": %d,
                                  "method": "TRANSFER",
                                  "note": "   ",
                                  "periodId": %d,
                                  "feeTypeId": %d,
                                  "payerName": "",
                                  "amount": 450000
                                }
                                """.formatted(apt1.getId(), openPeriod.getId(), serviceFee.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.note").value(nullValue()))
                .andExpect(jsonPath("$.payerName").value(nullValue()))
                .andExpect(jsonPath("$.paidFor.obligation.id").value(ob1.getId()));

        FeeObligation afterFull = feeObligationRepository.findById(ob1.getId()).orElseThrow();
        assertEquals(750000L, afterFull.getAmountPaid());
        assertEquals(ObligationStatus.PAID, afterFull.computeStatus());

        // 3. Overpayment rejected with 422 OVERPAYMENT
        mockMvc.perform(post("/api/payments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "apartmentId": %d,
                                  "method": "CASH",
                                  "obligationId": %d,
                                  "periodId": %d,
                                  "feeTypeId": %d,
                                  "amount": 1
                                }
                                """.formatted(apt1.getId(), ob1.getId(), openPeriod.getId(), serviceFee.getId())))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("OVERPAYMENT"))
                .andExpect(jsonPath("$.message").value("Không được nộp quá số tiền cần nộp của công nợ"));
    }

    @Test
    void voluntaryFeeAllowsMultiplePaymentsWithoutObligationAndVacantApartmentHasNullHousehold() throws Exception {
        for (int i = 0; i < 2; i++) {
            mockMvc.perform(post("/api/payments")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "apartmentId": %d,
                                      "method": "CASH",
                                      "periodId": %d,
                                      "feeTypeId": %d,
                                      "amount": 500000
                                    }
                                    """.formatted(aptVacant.getId(), openPeriod.getId(), voluntaryFee.getId())))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.paidFor.obligation").value(nullValue()))
                    .andExpect(jsonPath("$.paidFor.apartment.code").value("1502"))
                    .andExpect(jsonPath("$.paidFor.householdId").value(nullValue()))
                    .andExpect(jsonPath("$.amount").value(500000));
        }
        assertEquals(2, paymentRepository.count());
    }

    @Test
    void createPaymentHandlesNotFoundConflictsAndValidationErrors() throws Exception {
        // 404 apartment
        mockMvc.perform(post("/api/payments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "apartmentId": 999999,
                                  "method": "CASH",
                                  "periodId": %d,
                                  "feeTypeId": %d,
                                  "amount": 100000
                                }
                                """.formatted(openPeriod.getId(), serviceFee.getId())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Không tìm thấy căn hộ"));

        // 404 period
        mockMvc.perform(post("/api/payments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "apartmentId": %d,
                                  "method": "CASH",
                                  "periodId": 999999,
                                  "feeTypeId": %d,
                                  "amount": 100000
                                }
                                """.formatted(apt1.getId(), serviceFee.getId())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Không tìm thấy đợt thu phí với mã 999999"));

        // 404 feeType
        mockMvc.perform(post("/api/payments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "apartmentId": %d,
                                  "method": "CASH",
                                  "periodId": %d,
                                  "feeTypeId": 999999,
                                  "amount": 100000
                                }
                                """.formatted(apt1.getId(), openPeriod.getId())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Không tìm thấy loại phí với mã 999999"));

        // 404 obligation
        mockMvc.perform(post("/api/payments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "apartmentId": %d,
                                  "method": "CASH",
                                  "obligationId": 999999,
                                  "periodId": %d,
                                  "feeTypeId": %d,
                                  "amount": 100000
                                }
                                """.formatted(apt1.getId(), openPeriod.getId(), serviceFee.getId())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Không tìm thấy công nợ với mã 999999"));

        // 409 PERIOD_NOT_OPEN (DRAFT & CLOSED)
        for (CollectionPeriod nonOpen : new CollectionPeriod[]{draftPeriod, closedPeriod}) {
            mockMvc.perform(post("/api/payments")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "apartmentId": %d,
                                      "method": "CASH",
                                      "periodId": %d,
                                      "feeTypeId": %d,
                                      "amount": 100000
                                    }
                                    """.formatted(apt1.getId(), nonOpen.getId(), serviceFee.getId())))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("PERIOD_NOT_OPEN"))
                    .andExpect(jsonPath("$.message").value("Không thể nộp khoản tiền cho đợt thu chưa phát hành hoặc đã đóng."));
        }

        // 409 CONFLICT_PAYMENT: fee not in period
        mockMvc.perform(post("/api/payments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "apartmentId": %d,
                                  "method": "CASH",
                                  "periodId": %d,
                                  "feeTypeId": %d,
                                  "amount": 100000
                                }
                                """.formatted(apt1.getId(), openPeriod.getId(), unattachedFee.getId())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT_PAYMENT"))
                .andExpect(jsonPath("$.message").value("Không tìm thấy loại phí ứng với đợt thu."));

        // 409 CONFLICT_PAYMENT: non-voluntary fee with no obligation for apartment
        Apartment newApt = support.createApartment("1599", 15, "50.00", ApartmentStatus.VACANT);
        mockMvc.perform(post("/api/payments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "apartmentId": %d,
                                  "method": "CASH",
                                  "periodId": %d,
                                  "feeTypeId": %d,
                                  "amount": 100000
                                }
                                """.formatted(newApt.getId(), openPeriod.getId(), serviceFee.getId())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT_PAYMENT"))
                .andExpect(jsonPath("$.message").value("Căn hộ không có công nợ phù hợp."));

        // 409 CONFLICT_PAYMENT: obligation belongs to a different apartment
        mockMvc.perform(post("/api/payments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "apartmentId": %d,
                                  "method": "CASH",
                                  "obligationId": %d,
                                  "periodId": %d,
                                  "feeTypeId": %d,
                                  "amount": 100000
                                }
                                """.formatted(apt1.getId(), obVacant.getId(), openPeriod.getId(), serviceFee.getId())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT_PAYMENT"))
                .andExpect(jsonPath("$.message").value("Căn hộ không có công nợ này."));

        // 409 CONFLICT_PAYMENT: obligation belongs to another feeType (voluntary passed with mandatory obligation)
        mockMvc.perform(post("/api/payments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "apartmentId": %d,
                                  "method": "CASH",
                                  "obligationId": %d,
                                  "periodId": %d,
                                  "feeTypeId": %d,
                                  "amount": 100000
                                }
                                """.formatted(apt1.getId(), ob1.getId(), openPeriod.getId(), voluntaryFee.getId())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT_PAYMENT"))
                .andExpect(jsonPath("$.message").value("Xung đột dữ liệu khoản nộp"));

        // 400 VALIDATION_ERROR: amount <= 0 and unknown field
        mockMvc.perform(post("/api/payments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "apartmentId": %d,
                                  "method": "CASH",
                                  "periodId": %d,
                                  "feeTypeId": %d,
                                  "amount": 0
                                }
                                """.formatted(apt1.getId(), openPeriod.getId(), serviceFee.getId())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        mockMvc.perform(post("/api/payments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "apartmentId": %d,
                                  "method": "CASH",
                                  "periodId": %d,
                                  "feeTypeId": %d,
                                  "amount": 1000,
                                  "extraField": "nope"
                                }
                                """.formatted(apt1.getId(), openPeriod.getId(), serviceFee.getId())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void getPaymentByIdWorksForStaffEvenWhenCollectorIsLocked() throws Exception {
        mockMvc.perform(post("/api/payments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "apartmentId": %d,
                                  "method": "CASH",
                                  "obligationId": %d,
                                  "periodId": %d,
                                  "feeTypeId": %d,
                                  "amount": 250000
                                }
                                """.formatted(apt1.getId(), ob1.getId(), openPeriod.getId(), serviceFee.getId())))
                .andExpect(status().isCreated());

        Long paymentId = paymentRepository.findAll().get(0).getId();

        // Lock collector account; receipt must still display collector's name
        accountant.setStatus(AccountStatus.LOCKED);
        userAccountRepository.save(accountant);

        mockMvc.perform(get("/api/payments/{id}", paymentId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(paymentId))
                .andExpect(jsonPath("$.collectedBy.id").value(accountant.getId()))
                .andExpect(jsonPath("$.collectedBy.fullName").value("User pay_accountant"));

        mockMvc.perform(get("/api/payments/{id}", 999999L)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Không tìm thấy khoản nộp"));
    }

    @Test
    void cancelPaymentRevertsObligationAndEnforcesRoleAndStatusRules() throws Exception {
        // Record payment
        mockMvc.perform(post("/api/payments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "apartmentId": %d,
                                  "method": "CASH",
                                  "obligationId": %d,
                                  "periodId": %d,
                                  "feeTypeId": %d,
                                  "amount": 750000
                                }
                                """.formatted(apt1.getId(), ob1.getId(), openPeriod.getId(), serviceFee.getId())))
                .andExpect(status().isCreated());

        Long paymentId = paymentRepository.findAll().get(0).getId();

        // STAFF cannot create or cancel; ACCOUNTANT cannot cancel
        mockMvc.perform(post("/api/payments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "apartmentId": %d,
                                  "method": "CASH",
                                  "periodId": %d,
                                  "feeTypeId": %d,
                                  "amount": 1000
                                }
                                """.formatted(apt1.getId(), openPeriod.getId(), voluntaryFee.getId())))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/payments/{id}/cancel", paymentId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "reason": "Nhập nhầm số tiền" }
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/payments/{id}/cancel", paymentId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "reason": "Nhập nhầm số tiền" }
                                """))
                .andExpect(status().isForbidden());

        // Blank reason -> 400
        mockMvc.perform(post("/api/payments/{id}/cancel", paymentId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "reason": "   " }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        // 404
        mockMvc.perform(post("/api/payments/{id}/cancel", 999999L)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "reason": "Không tồn tại" }
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Không tìm thấy khoản nộp"));

        // ADMIN cancels successfully -> 204 & obligation reverted to UNPAID
        mockMvc.perform(post("/api/payments/{id}/cancel", paymentId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "reason": "  Nhập nhầm số tiền  " }
                                """))
                .andExpect(status().isNoContent());

        Payment cancelled = paymentRepository.findById(paymentId).orElseThrow();
        assertEquals(PaymentStatus.CANCELLED, cancelled.getStatus());
        assertEquals("Nhập nhầm số tiền", cancelled.getCancelReason());

        FeeObligation reverted = feeObligationRepository.findById(ob1.getId()).orElseThrow();
        assertEquals(0L, reverted.getAmountPaid());
        assertEquals(ObligationStatus.UNPAID, reverted.computeStatus());

        // Cancelling again -> 409 PAYMENT_CANCELLED
        mockMvc.perform(post("/api/payments/{id}/cancel", paymentId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "reason": "Hủy lần 2" }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PAYMENT_CANCELLED"))
                .andExpect(jsonPath("$.message").value("Không thể hủy khoản nộp đã bị hủy"));

        // Cannot cancel a payment in a CLOSED period -> 409 PERIOD_CLOSED
        mockMvc.perform(post("/api/payments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "apartmentId": %d,
                                  "method": "CASH",
                                  "periodId": %d,
                                  "feeTypeId": %d,
                                  "amount": 100000
                                }
                                """.formatted(apt1.getId(), openPeriod.getId(), voluntaryFee.getId())))
                .andExpect(status().isCreated());

        Long voluntaryPaymentId = paymentRepository.findAll().stream()
                .filter(p -> p.getObligationId() == null)
                .findFirst()
                .orElseThrow()
                .getId();

        openPeriod.setStatus(PeriodStatus.CLOSED);
        collectionPeriodRepository.save(openPeriod);

        mockMvc.perform(post("/api/payments/{id}/cancel", voluntaryPaymentId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "reason": "Hủy sau khi đóng" }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PERIOD_CLOSED"))
                .andExpect(jsonPath("$.message").value("Không thể hủy khoản nộp trong đợt thu đã chốt"));
    }

    private FeeObligation saveObligation(
            CollectionPeriod period,
            FeeType feeType,
            Apartment apartment,
            Household household,
            long unitPrice,
            String quantity,
            long amountDue
    ) {
        FeeObligation obligation = new FeeObligation();
        obligation.setPeriodId(period.getId());
        obligation.setFeeTypeId(feeType.getId());
        obligation.setApartmentId(apartment.getId());
        obligation.setHouseholdId(household != null ? household.getId() : null);
        obligation.setUnitPrice(unitPrice);
        obligation.setQuantity(new BigDecimal(quantity));
        obligation.setAmountDue(amountDue);
        obligation.setAmountPaid(0L);
        return feeObligationRepository.save(obligation);
    }
}
