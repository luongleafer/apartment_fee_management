package com.bluemoon.billing;

import com.bluemoon.billing.entity.FeeObligation;
import com.bluemoon.billing.repository.FeeObligationRepository;
import com.bluemoon.fee.api.CalcMethod;
import com.bluemoon.fee.api.PeriodStatus;
import com.bluemoon.fee.api.PeriodType;
import com.bluemoon.fee.entity.CollectionPeriod;
import com.bluemoon.fee.entity.FeeType;
import com.bluemoon.fee.repository.CollectionPeriodRepository;
import com.bluemoon.fee.repository.FeeTypeRepository;
import com.bluemoon.identity.entity.AccountStatus;
import com.bluemoon.identity.entity.Role;
import com.bluemoon.identity.entity.UserAccount;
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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BillingPeriodControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private BillingTestSupport support;

    @Autowired
    private TestUsers testUsers;

    @Autowired
    private FeeObligationRepository feeObligationRepository;

    @Autowired
    private CollectionPeriodRepository collectionPeriodRepository;

    @Autowired
    private FeeTypeRepository feeTypeRepository;

    @Autowired
    private Clock clock;

    private String adminToken;
    private String accountantToken;
    private String staffToken;

    @BeforeEach
    void setUp() {
        support.cleanAll();

        UserAccount admin = testUsers.create("billing_admin", Role.ADMIN, AccountStatus.ACTIVE, false);
        UserAccount accountant = testUsers.create("billing_accountant", Role.ACCOUNTANT, AccountStatus.ACTIVE, false);
        UserAccount staff = testUsers.create("billing_staff", Role.STAFF, AccountStatus.ACTIVE, false);

        adminToken = testUsers.tokenFor(admin);
        accountantToken = testUsers.tokenFor(accountant);
        staffToken = testUsers.tokenFor(staff);
    }

    @AfterEach
    void tearDown() {
        support.cleanAll();
    }

    @Test
    void publishGeneratesPerM2ObligationsForOccupiedAndVacantApartmentsAndSkipsVoluntaryAndV2AndZeroAmount() throws Exception {
        Apartment apt1 = support.createApartment("1001", 10, "75.55", ApartmentStatus.OCCUPIED);
        Household hh1 = support.createHousehold(apt1, LocalDate.of(2025, 1, 1), null);
        Apartment apt2 = support.createApartment("1002", 10, "80.00", ApartmentStatus.VACANT);

        FeeType serviceFee = support.createFeeType("Phí dịch vụ", 5000L, CalcMethod.PER_M2, true);
        FeeType zeroFee = support.createFeeType("Phí miễn phí", 0L, CalcMethod.PER_M2, true);
        FeeType voluntaryFee = support.createFeeType("Quỹ vì người nghèo", 0L, CalcMethod.VOLUNTARY, true);
        FeeType vehicleFee = support.createFeeType("Phí gửi xe", 70000L, CalcMethod.PER_VEHICLE, true);
        FeeType importedFee = support.createFeeType("Tiền điện", 0L, CalcMethod.IMPORTED, true);

        LocalDate today = LocalDate.now(clock);
        CollectionPeriod period = support.createPeriod(
                "Đợt thu tháng hiện tại",
                PeriodType.MONTHLY,
                today.minusDays(10),
                today.minusDays(1),
                today, // publishing ON paymentDueDate is allowed
                PeriodStatus.DRAFT
        );
        // Override price 1001 -> 75.55 * 1001 = 75625.55 -> HALF_UP = 75626
        support.attachFee(period, serviceFee, 1001L);
        support.attachFee(period, zeroFee, 0L);
        support.attachFee(period, voluntaryFee, 0L);
        support.attachFee(period, vehicleFee, 70000L);
        support.attachFee(period, importedFee, 0L);

        mockMvc.perform(post("/api/periods/{id}/publish", period.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.periodId").value(period.getId()))
                .andExpect(jsonPath("$.publishedObligations").value(2));

        CollectionPeriod updatedPeriod = collectionPeriodRepository.findById(period.getId()).orElseThrow();
        assertEquals(PeriodStatus.OPEN, updatedPeriod.getStatus());

        List<FeeObligation> obligations = feeObligationRepository.findAll();
        assertEquals(2, obligations.size());

        Map<Long, FeeObligation> byAptId = obligations.stream()
                .collect(Collectors.toMap(FeeObligation::getApartmentId, Function.identity()));

        FeeObligation ob1 = byAptId.get(apt1.getId());
        assertEquals(hh1.getId(), ob1.getHouseholdId());
        assertEquals(1001L, ob1.getUnitPrice());
        assertEquals(0, new BigDecimal("75.55").compareTo(ob1.getQuantity()));
        assertEquals(75626L, ob1.getAmountDue());
        assertEquals(0L, ob1.getAmountPaid());

        FeeObligation ob2 = byAptId.get(apt2.getId());
        assertNull(ob2.getHouseholdId());
        assertEquals(1001L, ob2.getUnitPrice());
        assertEquals(0, new BigDecimal("80.00").compareTo(ob2.getQuantity()));
        assertEquals(80080L, ob2.getAmountDue());
        assertEquals(0L, ob2.getAmountPaid());
    }

    @Test
    void publishVoluntaryOnlyCampaignSucceedsWithZeroObligations() throws Exception {
        support.createApartment("1101", 11, "60.00", ApartmentStatus.VACANT);
        FeeType charity = support.createFeeType("Ủng hộ lũ lụt", 0L, CalcMethod.VOLUNTARY, true);

        LocalDate today = LocalDate.now(clock);
        CollectionPeriod period = support.createPeriod(
                "Chiến dịch ủng hộ",
                PeriodType.CAMPAIGN,
                today,
                today.plusDays(10),
                today.plusDays(15),
                PeriodStatus.DRAFT
        );
        support.attachFee(period, charity, 0L);

        mockMvc.perform(post("/api/periods/{id}/publish", period.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.periodId").value(period.getId()))
                .andExpect(jsonPath("$.publishedObligations").value(0));

        assertEquals(PeriodStatus.OPEN, collectionPeriodRepository.findById(period.getId()).orElseThrow().getStatus());
        assertEquals(0, feeObligationRepository.count());
    }

    @Test
    void publishErrorCasesFollowDocumentedPriority() throws Exception {
        LocalDate today = LocalDate.now(clock);

        // 1. Not found -> 404
        mockMvc.perform(post("/api/periods/{id}/publish", 999999L)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Không tìm thấy đợt thu phí với mã 999999"));

        // 2. Not DRAFT (even if past due date & empty) -> 409 PERIOD_PUBLISHED
        CollectionPeriod alreadyOpen = support.createPeriod(
                "Đã phát hành",
                PeriodType.MONTHLY,
                today.minusDays(30),
                today.minusDays(10),
                today.minusDays(5),
                PeriodStatus.OPEN
        );
        mockMvc.perform(post("/api/periods/{id}/publish", alreadyOpen.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PERIOD_PUBLISHED"))
                .andExpect(jsonPath("$.message").value("Không thể phát hành đợt thu đã phát hành hoặc đã đóng"));

        CollectionPeriod alreadyClosed = support.createPeriod(
                "Đã đóng",
                PeriodType.MONTHLY,
                today.minusDays(30),
                today.minusDays(10),
                today.minusDays(5),
                PeriodStatus.CLOSED
        );
        mockMvc.perform(post("/api/periods/{id}/publish", alreadyClosed.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PERIOD_PUBLISHED"));

        // 3. Past paymentDueDate (even if empty / inactive fee) -> 422 CANNOT_PUBLISH
        CollectionPeriod overdueDraft = support.createPeriod(
                "Quá hạn",
                PeriodType.MONTHLY,
                today.minusDays(20),
                today.minusDays(5),
                today.minusDays(1),
                PeriodStatus.DRAFT
        );
        mockMvc.perform(post("/api/periods/{id}/publish", overdueDraft.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("CANNOT_PUBLISH"))
                .andExpect(jsonPath("$.message").value("Không thể phát hành đợt thu sau hạn nộp phí"));

        // 4. Contains inactive fee -> 422 INACTIVE_FEE_TYPE
        FeeType inactiveFee = support.createFeeType("Phí cũ", 5000L, CalcMethod.PER_M2, true);
        CollectionPeriod periodWithInactive = support.createPeriod(
                "Chứa phí ngừng",
                PeriodType.MONTHLY,
                today,
                today.plusDays(10),
                today.plusDays(15),
                PeriodStatus.DRAFT
        );
        support.attachFee(periodWithInactive, inactiveFee, 5000L);
        inactiveFee.setActive(false);
        feeTypeRepository.save(inactiveFee);

        mockMvc.perform(post("/api/periods/{id}/publish", periodWithInactive.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INACTIVE_FEE_TYPE"))
                .andExpect(jsonPath("$.message").value("Đợt thu phí chứa loại phí không hợp lệ."));

        // 5. Empty period -> 422 EMPTY_PERIOD
        CollectionPeriod emptyPeriod = support.createPeriod(
                "Đợt trống",
                PeriodType.MONTHLY,
                today,
                today.plusDays(10),
                today.plusDays(15),
                PeriodStatus.DRAFT
        );
        mockMvc.perform(post("/api/periods/{id}/publish", emptyPeriod.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("EMPTY_PERIOD"))
                .andExpect(jsonPath("$.message").value("Đợt thu phí chưa được thêm loại phí nào."));

        assertEquals(PeriodStatus.DRAFT, collectionPeriodRepository.findById(emptyPeriod.getId()).orElseThrow().getStatus());
    }

    @Test
    void closeTransitionsOpenToClosedAndRejectsInvalidStates() throws Exception {
        LocalDate today = LocalDate.now(clock);
        CollectionPeriod draft = support.createPeriod(
                "Đợt nháp",
                PeriodType.MONTHLY,
                today,
                today.plusDays(10),
                today.plusDays(15),
                PeriodStatus.DRAFT
        );
        CollectionPeriod open = support.createPeriod(
                "Đợt mở",
                PeriodType.MONTHLY,
                today,
                today.plusDays(10),
                today.plusDays(15),
                PeriodStatus.OPEN
        );

        // 404
        mockMvc.perform(post("/api/periods/{id}/close", 999999L)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Không tìm thấy đợt thu phí với mã 999999"));

        // 409 UNPUBLISHED_PERIOD
        mockMvc.perform(post("/api/periods/{id}/close", draft.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("UNPUBLISHED_PERIOD"))
                .andExpect(jsonPath("$.message").value("Không thể đóng đợt thu chưa phát hành"));

        // 204 success
        mockMvc.perform(post("/api/periods/{id}/close", open.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken))
                .andExpect(status().isNoContent());

        assertEquals(PeriodStatus.CLOSED, collectionPeriodRepository.findById(open.getId()).orElseThrow().getStatus());

        // 409 PERIOD_CLOSED
        mockMvc.perform(post("/api/periods/{id}/close", open.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PERIOD_CLOSED"))
                .andExpect(jsonPath("$.message").value("Đợt thu đã được đóng"));
    }

    @Test
    void staffCannotPublishOrClosePeriods() throws Exception {
        LocalDate today = LocalDate.now(clock);
        CollectionPeriod period = support.createPeriod(
                "Đợt tháng 12",
                PeriodType.MONTHLY,
                today,
                today.plusDays(10),
                today.plusDays(15),
                PeriodStatus.DRAFT
        );

        mockMvc.perform(post("/api/periods/{id}/publish", period.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mockMvc.perform(post("/api/periods/{id}/close", period.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }
}
