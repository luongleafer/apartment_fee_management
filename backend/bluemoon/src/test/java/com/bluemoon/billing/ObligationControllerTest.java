package com.bluemoon.billing;

import com.bluemoon.billing.entity.FeeObligation;
import com.bluemoon.billing.repository.FeeObligationRepository;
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
import java.time.LocalDate;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ObligationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private BillingTestSupport support;

    @Autowired
    private TestUsers testUsers;

    @Autowired
    private FeeObligationRepository feeObligationRepository;

    private String staffToken;
    private Apartment apt1;
    private Apartment apt2;
    private Household hh1;
    private Household hhOld;
    private CollectionPeriod period1;
    private CollectionPeriod period2;
    private FeeType serviceFee;
    private FeeType managementFee;
    private FeeObligation obUnpaid;
    private FeeObligation obPartial;
    private FeeObligation obPaid;
    private FeeObligation obVacant;

    @BeforeEach
    void setUp() {
        support.cleanAll();

        UserAccount staff = testUsers.create("ob_staff", Role.STAFF, AccountStatus.ACTIVE, false);
        staffToken = testUsers.tokenFor(staff);

        apt1 = support.createApartment("1201", 12, "75.50", ApartmentStatus.OCCUPIED);
        hhOld = support.createHousehold(apt1, LocalDate.of(2024, 1, 1), LocalDate.of(2025, 6, 30));
        hh1 = support.createHousehold(apt1, LocalDate.of(2025, 7, 1), null);

        apt2 = support.createApartment("1202", 12, "90.00", ApartmentStatus.VACANT);

        serviceFee = support.createFeeType("Phí dịch vụ", 7000L, CalcMethod.PER_M2, true);
        managementFee = support.createFeeType("Phí quản lý", 8000L, CalcMethod.PER_M2, true);

        period1 = support.createPeriod(
                "Tháng 11/2026",
                PeriodType.MONTHLY,
                LocalDate.of(2026, 11, 1),
                LocalDate.of(2026, 11, 30),
                LocalDate.of(2026, 12, 5),
                PeriodStatus.OPEN
        );
        period2 = support.createPeriod(
                "Tháng 12/2026",
                PeriodType.MONTHLY,
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 31),
                LocalDate.of(2027, 1, 5),
                PeriodStatus.OPEN
        );

        support.attachFee(period1, serviceFee, 7000L);
        support.attachFee(period1, managementFee, 8000L);
        support.attachFee(period2, serviceFee, 7000L);

        obUnpaid = saveObligation(period1, serviceFee, apt1, hh1, 7000L, "75.50", 528500L, 0L);
        obPartial = saveObligation(period1, managementFee, apt1, hh1, 8000L, "75.50", 604000L, 200000L);
        obPaid = saveObligation(period2, serviceFee, apt1, hhOld, 7000L, "75.50", 528500L, 528500L);
        obVacant = saveObligation(period1, serviceFee, apt2, null, 7000L, "90.00", 630000L, 0L);
    }

    @AfterEach
    void tearDown() {
        support.cleanAll();
    }

    @Test
    void getObligationByIdReturnsFullDetailsAnd404WhenMissing() throws Exception {
        mockMvc.perform(get("/api/obligations/{id}", obPartial.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(obPartial.getId()))
                .andExpect(jsonPath("$.collectionPeriod.id").value(period1.getId()))
                .andExpect(jsonPath("$.collectionPeriod.name").value("Tháng 11/2026"))
                .andExpect(jsonPath("$.collectionPeriod.type").value("MONTHLY"))
                .andExpect(jsonPath("$.collectionPeriod.startDate").value("2026-11-01"))
                .andExpect(jsonPath("$.collectionPeriod.endDate").value("2026-11-30"))
                .andExpect(jsonPath("$.collectionPeriod.paymentDueDate").value("2026-12-05"))
                .andExpect(jsonPath("$.feeType.id").value(managementFee.getId()))
                .andExpect(jsonPath("$.feeType.name").value("Phí quản lý"))
                .andExpect(jsonPath("$.apartment.id").value(apt1.getId()))
                .andExpect(jsonPath("$.apartment.code").value("1201"))
                .andExpect(jsonPath("$.householdId").value(hh1.getId()))
                .andExpect(jsonPath("$.unitPrice").value(8000))
                .andExpect(jsonPath("$.quantity").value(75.5))
                .andExpect(jsonPath("$.amountDue").value(604000))
                .andExpect(jsonPath("$.amountPaid").value(200000))
                .andExpect(jsonPath("$.status").value("PARTIAL"));

        mockMvc.perform(get("/api/obligations/{id}", obVacant.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.apartment.code").value("1202"))
                .andExpect(jsonPath("$.householdId").value(nullValue()))
                .andExpect(jsonPath("$.status").value("UNPAID"));

        mockMvc.perform(get("/api/obligations/{id}", 999999L)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Không tìm thấy công nợ với mã 999999"));
    }

    @Test
    void listObligationsSupportsFiltersSortingAndPagination() throws Exception {
        // Filter by status (case-insensitive)
        mockMvc.perform(get("/api/obligations")
                        .param("status", "partial")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(obPartial.getId()))
                .andExpect(jsonPath("$.totalElements").value(1));

        mockMvc.perform(get("/api/obligations")
                        .param("status", "PAID")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(obPaid.getId()));

        // Combined filter + sort desc
        mockMvc.perform(get("/api/obligations")
                        .param("periodId", period1.getId().toString())
                        .param("apartmentId", apt1.getId().toString())
                        .param("sort", "amountDue,desc")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].id").value(obPartial.getId()))
                .andExpect(jsonPath("$.content[1].id").value(obUnpaid.getId()));

        // Invalid sort field -> 400
        mockMvc.perform(get("/api/obligations")
                        .param("sort", "householdId,asc")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        // Invalid status enum -> 400
        mockMvc.perform(get("/api/obligations")
                        .param("status", "INVALID")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void listByHouseholdReturnsOnlyHouseholdSnapshotObligationsAndValidatesExistenceAndSort() throws Exception {
        // hh1 has 2 obligations (obUnpaid, obPartial); obPaid belongs to hhOld on the same apartment!
        mockMvc.perform(get("/api/households/{id}/obligations", hh1.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].id").value(obUnpaid.getId()))
                .andExpect(jsonPath("$.content[1].id").value(obPartial.getId()));

        // Filter hh1 by status
        mockMvc.perform(get("/api/households/{id}/obligations", hh1.getId())
                        .param("status", "unpaid")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(obUnpaid.getId()));

        // Household with no matching obligations -> 200 empty content
        Apartment apt3 = support.createApartment("1203", 12, "65.00", ApartmentStatus.OCCUPIED);
        Household hhEmpty = support.createHousehold(apt3, LocalDate.of(2026, 1, 1), null);
        mockMvc.perform(get("/api/households/{id}/obligations", hhEmpty.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.totalElements").value(0));

        // Missing household -> 404
        mockMvc.perform(get("/api/households/{id}/obligations", 999999L)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Không tìm thấy hộ gia đình"));

        // apartmentId is NOT allowed in household obligations sort whitelist -> 400
        mockMvc.perform(get("/api/households/{id}/obligations", hh1.getId())
                        .param("sort", "apartmentId,asc")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    private FeeObligation saveObligation(
            CollectionPeriod period,
            FeeType feeType,
            Apartment apartment,
            Household household,
            long unitPrice,
            String quantity,
            long amountDue,
            long amountPaid
    ) {
        FeeObligation obligation = new FeeObligation();
        obligation.setPeriodId(period.getId());
        obligation.setFeeTypeId(feeType.getId());
        obligation.setApartmentId(apartment.getId());
        obligation.setHouseholdId(household != null ? household.getId() : null);
        obligation.setUnitPrice(unitPrice);
        obligation.setQuantity(new BigDecimal(quantity));
        obligation.setAmountDue(amountDue);
        obligation.setAmountPaid(amountPaid);
        return feeObligationRepository.save(obligation);
    }
}
