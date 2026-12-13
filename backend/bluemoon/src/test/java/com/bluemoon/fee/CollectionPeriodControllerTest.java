package com.bluemoon.fee;

import com.bluemoon.fee.api.CalcMethod;
import com.bluemoon.fee.api.PeriodStatus;
import com.bluemoon.fee.api.PeriodType;
import com.bluemoon.fee.entity.CollectionPeriod;
import com.bluemoon.fee.entity.FeeType;
import com.bluemoon.fee.repository.CollectionPeriodRepository;
import com.bluemoon.fee.repository.FeeTypeRepository;
import com.bluemoon.fee.repository.PeriodFeeRepository;
import com.bluemoon.identity.entity.AccountStatus;
import com.bluemoon.identity.entity.Role;
import com.bluemoon.identity.entity.UserAccount;
import com.bluemoon.identity.repository.UserAccountRepository;
import com.bluemoon.support.TestUsers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;

import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CollectionPeriodControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TestUsers testUsers;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private PeriodFeeRepository periodFeeRepository;

    @Autowired
    private CollectionPeriodRepository collectionPeriodRepository;

    @Autowired
    private FeeTypeRepository feeTypeRepository;

    private String adminToken;
    private String accountantToken;
    private String staffToken;

    @BeforeEach
    void setUp() {
        periodFeeRepository.deleteAll();
        collectionPeriodRepository.deleteAll();
        feeTypeRepository.deleteAll();
        userAccountRepository.deleteAll();

        UserAccount admin = testUsers.create("period_admin", Role.ADMIN, AccountStatus.ACTIVE, false);
        UserAccount accountant = testUsers.create("period_accountant", Role.ACCOUNTANT, AccountStatus.ACTIVE, false);
        UserAccount staff = testUsers.create("period_staff", Role.STAFF, AccountStatus.ACTIVE, false);

        adminToken = testUsers.tokenFor(admin);
        accountantToken = testUsers.tokenFor(accountant);
        staffToken = testUsers.tokenFor(staff);
    }

    @Test
    void createAndGetPeriod() throws Exception {
        mockMvc.perform(post("/api/periods")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                 {
                                                   "name": "Thu phí tháng 12/2026",
                                                   "type": "MONTHLY",
                                                   "startDate": "2026-12-01",
                                                   "endDate": "2026-12-31",
                                                   "paymentDueDate": "2027-01-10"
                                                 }
                                                 """))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, endsWith("/api/periods/" + collectionPeriodRepository.findAll().get(0).getId())))
                .andExpect(jsonPath("$.name").value("Thu phí tháng 12/2026"))
                .andExpect(jsonPath("$.type").value("MONTHLY"))
                .andExpect(jsonPath("$.startDate").value("2026-12-01"))
                .andExpect(jsonPath("$.endDate").value("2026-12-31"))
                .andExpect(jsonPath("$.paymentDueDate").value("2027-01-10"))
                .andExpect(jsonPath("$.status").value("DRAFT"));

        Long id = collectionPeriodRepository.findAll().get(0).getId();

        mockMvc.perform(get("/api/periods/" + id)
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.status").value("DRAFT"));
    }

    @Test
    void createPeriodRejectsInvalidDatesAndMissingFields() throws Exception {
        mockMvc.perform(post("/api/periods")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                 {
                                                   "name": "Invalid dates",
                                                   "type": "MONTHLY",
                                                   "startDate": "2026-12-31",
                                                   "endDate": "2026-12-31",
                                                   "paymentDueDate": "2027-01-10"
                                                 }
                                                 """))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_DATE_RANGE"))
                .andExpect(jsonPath("$.message").value("Ngày kết thúc đợt thu phải sau ngày bắt đầu đợt thu"));

        mockMvc.perform(post("/api/periods")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                 {
                                                   "name": "Due before end",
                                                   "type": "MONTHLY",
                                                   "startDate": "2026-12-01",
                                                   "endDate": "2026-12-31",
                                                   "paymentDueDate": "2026-12-30"
                                                 }
                                                 """))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_DUE_DATE"))
                .andExpect(jsonPath("$.message").value("Hạn nộp phí phải ở sau hoặc trùng với ngày kết thúc đợt thu"));

        // Boundary: paymentDueDate == endDate is allowed
        mockMvc.perform(post("/api/periods")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                 {
                                                   "name": "Due on end date",
                                                   "type": "MONTHLY",
                                                   "startDate": "2026-12-01",
                                                   "endDate": "2026-12-31",
                                                   "paymentDueDate": "2026-12-31"
                                                 }
                                                 """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.paymentDueDate").value("2026-12-31"));

        mockMvc.perform(post("/api/periods")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors", hasSize(5)));
    }

    @Test
    void databaseCheckConstraintEnforcesPaymentDueDateNotBeforeEndDate() {
        CollectionPeriod invalid = new CollectionPeriod();
        invalid.setName("DB check test");
        invalid.setType(PeriodType.MONTHLY);
        invalid.setStartDate(LocalDate.of(2026, 12, 1));
        invalid.setEndDate(LocalDate.of(2026, 12, 31));
        invalid.setPaymentDueDate(LocalDate.of(2026, 12, 30));
        invalid.setStatus(PeriodStatus.DRAFT);

        assertThrows(DataIntegrityViolationException.class,
                     () -> collectionPeriodRepository.saveAndFlush(invalid));
    }

    @Test
    void listPeriodsSupportsFilteringAndPagination() throws Exception {
        savePeriod("Tháng 11", PeriodType.MONTHLY, PeriodStatus.CLOSED);
        savePeriod("Tháng 12", PeriodType.MONTHLY, PeriodStatus.OPEN);
        savePeriod("Quỹ vì người nghèo", PeriodType.CAMPAIGN, PeriodStatus.DRAFT);

        mockMvc.perform(get("/api/periods")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                                .param("type", "monthly")
                                .param("status", "OPEN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].name").value("Tháng 12"))
                .andExpect(jsonPath("$.totalElements").value(1));

        mockMvc.perform(get("/api/periods")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                                .param("status", "invalid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void patchPeriodAllowsDraftAndOpenMetadataEditsButBlocksStatusAndClosed() throws Exception {
        CollectionPeriod draft = savePeriod("Đợt nháp", PeriodType.MONTHLY, PeriodStatus.DRAFT);
        CollectionPeriod open = savePeriod("Đợt mở", PeriodType.MONTHLY, PeriodStatus.OPEN);
        CollectionPeriod closed = savePeriod("Đợt đóng", PeriodType.MONTHLY, PeriodStatus.CLOSED);

        // DRAFT allows editing all fields except status
        mockMvc.perform(patch("/api/periods/" + draft.getId())
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                 {
                                                   "name": "Đợt nháp đã sửa",
                                                   "type": "CAMPAIGN",
                                                   "startDate": "2026-12-02",
                                                   "endDate": "2026-12-30",
                                                   "paymentDueDate": "2027-01-15"
                                                 }
                                                 """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Đợt nháp đã sửa"))
                .andExpect(jsonPath("$.type").value("CAMPAIGN"))
                .andExpect(jsonPath("$.startDate").value("2026-12-02"))
                .andExpect(jsonPath("$.endDate").value("2026-12-30"))
                .andExpect(jsonPath("$.paymentDueDate").value("2027-01-15"))
                .andExpect(jsonPath("$.status").value("DRAFT"));

        // OPEN allows editing name and paymentDueDate (and sending unchanged type/startDate/endDate)
        mockMvc.perform(patch("/api/periods/" + open.getId())
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                 {
                                                   "name": "Đợt mở đã sửa",
                                                   "type": "MONTHLY",
                                                   "startDate": "2026-12-01",
                                                   "endDate": "2026-12-31",
                                                   "paymentDueDate": "2027-01-20"
                                                 }
                                                 """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Đợt mở đã sửa"))
                .andExpect(jsonPath("$.paymentDueDate").value("2027-01-20"))
                .andExpect(jsonPath("$.status").value("OPEN"));

        // OPEN blocks changing startDate, endDate, or type -> 422 UNMODIFIABLE_FIELD
        mockMvc.perform(patch("/api/periods/" + open.getId())
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                 {
                                                   "name": "Không được lưu",
                                                   "startDate": "2026-12-05"
                                                 }
                                                 """))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("UNMODIFIABLE_FIELD"))
                .andExpect(jsonPath("$.message").value("Không thể chỉnh sửa thuộc tính đợt thu"));

        mockMvc.perform(patch("/api/periods/" + open.getId())
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                 {
                                                   "endDate": "2027-01-05"
                                                 }
                                                 """))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("UNMODIFIABLE_FIELD"))
                .andExpect(jsonPath("$.message").value("Không thể chỉnh sửa thuộc tính đợt thu"));

        mockMvc.perform(patch("/api/periods/" + open.getId())
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                 {
                                                   "type": "CAMPAIGN"
                                                 }
                                                 """))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("UNMODIFIABLE_FIELD"))
                .andExpect(jsonPath("$.message").value("Không thể chỉnh sửa thuộc tính đợt thu"));

        CollectionPeriod persistedOpen = collectionPeriodRepository.findById(open.getId()).orElseThrow();
        assertEquals("Đợt mở đã sửa", persistedOpen.getName());
        assertEquals(PeriodType.MONTHLY, persistedOpen.getType());
        assertEquals(LocalDate.of(2026, 12, 1), persistedOpen.getStartDate());
        assertEquals(LocalDate.of(2026, 12, 31), persistedOpen.getEndDate());

        // OPEN still enforces paymentDueDate >= endDate
        mockMvc.perform(patch("/api/periods/" + open.getId())
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                 {
                                                   "paymentDueDate": "2026-12-30"
                                                 }
                                                 """))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_DUE_DATE"));

        mockMvc.perform(patch("/api/periods/" + draft.getId())
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                 {
                                                   "status": "OPEN"
                                                 }
                                                 """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        assertEquals(PeriodStatus.DRAFT, collectionPeriodRepository.findById(draft.getId()).orElseThrow().getStatus());

        mockMvc.perform(patch("/api/periods/" + closed.getId())
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                 {
                                                   "name": "Không được sửa"
                                                 }
                                                 """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PERIOD_CLOSED"))
                .andExpect(jsonPath("$.message").value("Đợt thu đã đóng, không thể chỉnh sửa"));

        mockMvc.perform(patch("/api/periods/" + draft.getId())
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                 {
                                                   "name": "   "
                                                 }
                                                 """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        mockMvc.perform(patch("/api/periods/" + draft.getId())
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                 {
                                                   "paymentDueDate": "2026-12-29"
                                                 }
                                                 """))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_DUE_DATE"))
                .andExpect(jsonPath("$.message").value("Hạn nộp phí phải ở sau hoặc trùng với ngày kết thúc đợt thu"));

        mockMvc.perform(patch("/api/periods/" + draft.getId())
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                 {
                                                   "endDate": "2027-01-16"
                                                 }
                                                 """))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_DUE_DATE"))
                .andExpect(jsonPath("$.message").value("Hạn nộp phí phải ở sau hoặc trùng với ngày kết thúc đợt thu"));

        mockMvc.perform(patch("/api/periods/" + draft.getId())
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                 {
                                                   "paymentDueDate": "2026-12-30"
                                                 }
                                                 """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentDueDate").value("2026-12-30"));

        mockMvc.perform(patch("/api/periods/99999")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"name\":\"Missing\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Không tìm thấy đợt thu phí với mã 99999"));
    }

    @Test
    void updateAndGetPeriodFeesSupportsAddUpdateDeleteAndPriceIsolation() throws Exception {
        CollectionPeriod draft = savePeriod("Tháng 12", PeriodType.MONTHLY, PeriodStatus.DRAFT);
        FeeType serviceFee = saveFeeType("Phí dịch vụ", 10000L, CalcMethod.PER_M2, true);
        FeeType mgmtFee = saveFeeType("Phí quản lý", 7000L, CalcMethod.PER_M2, true);
        FeeType parkingFee = saveFeeType("Phí gửi xe", 70000L, CalcMethod.PER_VEHICLE, true);
        FeeType inactiveFee = saveFeeType("Phí cũ", 5000L, CalcMethod.IMPORTED, false);

        // Default action (omitted) inserts new fees with override or default feeType unitPrice
        mockMvc.perform(patch("/api/periods/" + draft.getId() + "/fees")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                 {
                                                   "fees": [
                                                     { "feeTypeId": %d, "overrideUnitPrice": 12000 },
                                                     { "feeTypeId": %d }
                                                   ]
                                                 }
                                                 """.formatted(serviceFee.getId(), mgmtFee.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(serviceFee.getId()))
                .andExpect(jsonPath("$[0].unitPrice").value(12000))
                .andExpect(jsonPath("$[0].overrideUnitPrice").doesNotExist())
                .andExpect(jsonPath("$[0].isActive").value(true))
                .andExpect(jsonPath("$[1].id").value(mgmtFee.getId()))
                .andExpect(jsonPath("$[1].unitPrice").value(7000))
                .andExpect(jsonPath("$[1].overrideUnitPrice").doesNotExist());

        // action=update on an existing fee updates overrideUnitPrice; omitting overrideUnitPrice keeps existing value
        mockMvc.perform(patch("/api/periods/" + draft.getId() + "/fees")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                 {
                                                   "fees": [
                                                     { "feeTypeId": %d, "overrideUnitPrice": 15000, "action": "update" },
                                                     { "feeTypeId": %d, "action": "UPDATE" }
                                                   ]
                                                 }
                                                 """.formatted(serviceFee.getId(), mgmtFee.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(serviceFee.getId()))
                .andExpect(jsonPath("$[0].unitPrice").value(15000))
                .andExpect(jsonPath("$[1].id").value(mgmtFee.getId()))
                .andExpect(jsonPath("$[1].unitPrice").value(7000));

        // Mixed batch: delete existing serviceFee, ignore absent inactiveFee delete, add parkingFee
        mockMvc.perform(patch("/api/periods/" + draft.getId() + "/fees")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                 {
                                                   "fees": [
                                                     { "feeTypeId": %d, "action": "delete" },
                                                     { "feeTypeId": %d, "action": "DELETE" },
                                                     { "feeTypeId": %d, "overrideUnitPrice": 80000, "action": "update" }
                                                   ]
                                                 }
                                                 """.formatted(serviceFee.getId(), inactiveFee.getId(), parkingFee.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(mgmtFee.getId()))
                .andExpect(jsonPath("$[0].unitPrice").value(7000))
                .andExpect(jsonPath("$[1].id").value(parkingFee.getId()))
                .andExpect(jsonPath("$[1].unitPrice").value(80000));

        // Changing fee type default unitPrice later does NOT change period's effective unitPrice
        mockMvc.perform(patch("/api/fee-types/" + mgmtFee.getId())
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                 {
                                                   "unitPrice": 9500
                                                 }
                                                 """))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/periods/" + draft.getId() + "/fees")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(mgmtFee.getId()))
                .andExpect(jsonPath("$[0].unitPrice").value(7000))
                .andExpect(jsonPath("$[0].overrideUnitPrice").doesNotExist())
                .andExpect(jsonPath("$[1].id").value(parkingFee.getId()))
                .andExpect(jsonPath("$[1].unitPrice").value(80000));

        // Deactivating a fee type that is already attached still allows editing its price or deleting it
        mockMvc.perform(patch("/api/fee-types/" + mgmtFee.getId())
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                 {
                                                   "active": false
                                                 }
                                                 """))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/periods/" + draft.getId() + "/fees")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                 {
                                                   "fees": [
                                                     { "feeTypeId": %d, "overrideUnitPrice": 7500, "action": "update" }
                                                   ]
                                                 }
                                                 """.formatted(mgmtFee.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].unitPrice").value(7500));

        mockMvc.perform(patch("/api/periods/" + draft.getId() + "/fees")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                 {
                                                   "fees": [
                                                     { "feeTypeId": %d, "action": "delete" }
                                                   ]
                                                 }
                                                 """.formatted(mgmtFee.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(parkingFee.getId()));
    }

    @Test
    void addPeriodFeesRejectsMissingInactiveMalformedAndNonDraftAtomically() throws Exception {
        CollectionPeriod draft = savePeriod("Tháng 12", PeriodType.MONTHLY, PeriodStatus.DRAFT);
        CollectionPeriod open = savePeriod("Tháng 11", PeriodType.MONTHLY, PeriodStatus.OPEN);
        CollectionPeriod closed = savePeriod("Tháng 10", PeriodType.MONTHLY, PeriodStatus.CLOSED);
        FeeType activeFee = saveFeeType("Phí dịch vụ", 10000L, CalcMethod.PER_M2, true);
        FeeType inactiveFee = saveFeeType("Phí cũ", 5000L, CalcMethod.IMPORTED, false);

        // Non-existent periodId -> 404
        mockMvc.perform(patch("/api/periods/99999/fees")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                 {
                                                   "fees": [ { "feeTypeId": %d } ]
                                                 }
                                                 """.formatted(activeFee.getId())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Không tìm thấy đợt thu phí với mã 99999"));

        // Non-existent feeTypeId -> 404 and rolls back the whole batch
        mockMvc.perform(patch("/api/periods/" + draft.getId() + "/fees")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                 {
                                                   "fees": [
                                                     { "feeTypeId": %d, "overrideUnitPrice": 10000 },
                                                     { "feeTypeId": 999999, "overrideUnitPrice": 5000 }
                                                   ]
                                                 }
                                                 """.formatted(activeFee.getId())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Không tìm thấy loại phí với mã 999999"));

        assertTrue(periodFeeRepository.findAllByPeriodIdWithFeeType(draft.getId()).isEmpty());

        // Inactive fee type -> 422 and rolls back
        mockMvc.perform(patch("/api/periods/" + draft.getId() + "/fees")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                 {
                                                   "fees": [
                                                     { "feeTypeId": %d },
                                                     { "feeTypeId": %d }
                                                   ]
                                                 }
                                                 """.formatted(activeFee.getId(), inactiveFee.getId())))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INACTIVE_FEE_TYPE"))
                .andExpect(jsonPath("$.message").value("Không thể thêm loại phí với mã " + inactiveFee.getId() + " do đã ngừng thu"));

        assertTrue(periodFeeRepository.findAllByPeriodIdWithFeeType(draft.getId()).isEmpty());

        // OPEN period -> 409 PERIOD_PUBLISHED
        mockMvc.perform(patch("/api/periods/" + open.getId() + "/fees")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                 {
                                                   "fees": [ { "feeTypeId": %d } ]
                                                 }
                                                 """.formatted(activeFee.getId())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PERIOD_PUBLISHED"))
                .andExpect(jsonPath("$.message").value("Không thể chỉnh sửa đợt thu phí đã phát hành hoặc đã đóng"));

        // CLOSED period -> 409 PERIOD_PUBLISHED
        mockMvc.perform(patch("/api/periods/" + closed.getId() + "/fees")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                 {
                                                   "fees": [ { "feeTypeId": %d } ]
                                                 }
                                                 """.formatted(activeFee.getId())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PERIOD_PUBLISHED"))
                .andExpect(jsonPath("$.message").value("Không thể chỉnh sửa đợt thu phí đã phát hành hoặc đã đóng"));

        // Malformed payload -> 400 VALIDATION_ERROR
        mockMvc.perform(patch("/api/periods/" + draft.getId() + "/fees")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"fees\": [\"abc\"]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        // Invalid action values -> 400 VALIDATION_ERROR
        mockMvc.perform(patch("/api/periods/" + draft.getId() + "/fees")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                 {
                                                   "fees": [ { "feeTypeId": %d, "action": "remove" } ]
                                                 }
                                                 """.formatted(activeFee.getId())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        mockMvc.perform(patch("/api/periods/" + draft.getId() + "/fees")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                 {
                                                   "fees": [ { "feeTypeId": %d, "action": "" } ]
                                                 }
                                                 """.formatted(activeFee.getId())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        // Non-existent feeTypeId on delete -> 404 NOT_FOUND
        mockMvc.perform(patch("/api/periods/" + draft.getId() + "/fees")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                 {
                                                   "fees": [ { "feeTypeId": 999999, "action": "delete" } ]
                                                 }
                                                 """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Không tìm thấy loại phí với mã 999999"));
    }

    @Test
    void staffCannotMutatePeriods() throws Exception {
        CollectionPeriod draft = savePeriod("Tháng 12", PeriodType.MONTHLY, PeriodStatus.DRAFT);
        FeeType fee = saveFeeType("Phí dịch vụ", 10000L, CalcMethod.PER_M2, true);

        mockMvc.perform(post("/api/periods")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                 {
                                                   "name": "Blocked",
                                                   "type": "MONTHLY",
                                                   "startDate": "2026-12-01",
                                                   "endDate": "2026-12-31",
                                                   "paymentDueDate": "2027-01-10"
                                                 }
                                                 """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mockMvc.perform(patch("/api/periods/" + draft.getId())
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"name\":\"Blocked\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mockMvc.perform(patch("/api/periods/" + draft.getId() + "/fees")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"fees\":[{\"feeTypeId\":" + fee.getId() + "}]}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    private CollectionPeriod savePeriod(String name, PeriodType type, PeriodStatus status) {
        CollectionPeriod period = new CollectionPeriod();
        period.setName(name);
        period.setType(type);
        period.setStartDate(LocalDate.of(2026, 12, 1));
        period.setEndDate(LocalDate.of(2026, 12, 31));
        period.setPaymentDueDate(LocalDate.of(2027, 1, 10));
        period.setStatus(status);
        return collectionPeriodRepository.save(period);
    }

    private FeeType saveFeeType(String name, long unitPrice, CalcMethod calcMethod, boolean active) {
        FeeType feeType = new FeeType();
        feeType.setName(name);
        feeType.setUnitPrice(unitPrice);
        feeType.setCalcMethod(calcMethod);
        feeType.setActive(active);
        return feeTypeRepository.save(feeType);
    }
}
