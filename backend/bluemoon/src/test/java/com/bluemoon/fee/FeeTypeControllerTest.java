package com.bluemoon.fee;

import com.bluemoon.fee.api.CalcMethod;
import com.bluemoon.fee.api.PeriodStatus;
import com.bluemoon.fee.api.PeriodType;
import com.bluemoon.fee.entity.CollectionPeriod;
import com.bluemoon.fee.entity.FeeType;
import com.bluemoon.fee.entity.PeriodFee;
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
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;

import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class FeeTypeControllerTest {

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

        UserAccount admin = testUsers.create("fee_admin", Role.ADMIN, AccountStatus.ACTIVE, false);
        UserAccount accountant = testUsers.create("fee_accountant", Role.ACCOUNTANT, AccountStatus.ACTIVE, false);
        UserAccount staff = testUsers.create("fee_staff", Role.STAFF, AccountStatus.ACTIVE, false);

        adminToken = testUsers.tokenFor(admin);
        accountantToken = testUsers.tokenFor(accountant);
        staffToken = testUsers.tokenFor(staff);
    }

    @Test
    void createAndGetFeeType() throws Exception {
        mockMvc.perform(post("/api/fee-types")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                 {
                                                   "name": "  Phí dịch vụ chung cư  ",
                                                   "unitPrice": 10000,
                                                   "calcMethod": "PER_M2"
                                                 }
                                                 """))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, endsWith("/api/fee-types/" + feeTypeRepository.findAll().get(0).getId())))
                .andExpect(jsonPath("$.name").value("Phí dịch vụ chung cư"))
                .andExpect(jsonPath("$.unitPrice").value(10000))
                .andExpect(jsonPath("$.calcMethod").value("PER_M2"))
                .andExpect(jsonPath("$.isActive").value(true));

        Long id = feeTypeRepository.findAll().get(0).getId();

        mockMvc.perform(get("/api/fee-types/" + id)
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.name").value("Phí dịch vụ chung cư"))
                .andExpect(jsonPath("$.unitPrice").value(10000))
                .andExpect(jsonPath("$.calcMethod").value("PER_M2"))
                .andExpect(jsonPath("$.isActive").value(true));
    }

    @Test
    void createFeeTypeValidationAndDuplicateErrors() throws Exception {
        mockMvc.perform(post("/api/fee-types")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                 {
                                                   "name": "",
                                                   "unitPrice": -500,
                                                   "calcMethod": null
                                                 }
                                                 """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors", hasSize(3)));

        saveFeeType("Phí quản lý", 7000L, CalcMethod.PER_M2, true);

        mockMvc.perform(post("/api/fee-types")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                 {
                                                   "name": "phí quản lý",
                                                   "unitPrice": 8000,
                                                   "calcMethod": "PER_M2"
                                                 }
                                                 """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("FEE_TYPE_EXISTS"))
                .andExpect(jsonPath("$.message").value("Tên loại phí đã tồn tại"));
    }

    @Test
    void getNonExistentFeeTypeReturns404() throws Exception {
        mockMvc.perform(get("/api/fee-types/99999")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Không tìm thấy loại phí với mã 99999"));
    }

    @Test
    void listFeeTypesSupportsFiltersPaginationAndRejectsInvalidParams() throws Exception {
        saveFeeType("Phí gửi xe máy", 70000L, CalcMethod.PER_VEHICLE, true);
        saveFeeType("Phí gửi ô tô", 1200000L, CalcMethod.PER_VEHICLE, false);
        saveFeeType("Phí dịch vụ", 10000L, CalcMethod.PER_M2, true);

        mockMvc.perform(get("/api/fee-types")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                                .param("active", "true")
                                .param("calcMethod", "PER_VEHICLE")
                                .param("name", "xe"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].name").value("Phí gửi xe máy"))
                .andExpect(jsonPath("$.content[0].isActive").value(true))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.totalElements").value(1));

        mockMvc.perform(get("/api/fee-types")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                                .param("page", "0")
                                .param("size", "2")
                                .param("sort", "unitPrice,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].name").value("Phí gửi ô tô"))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2));

        mockMvc.perform(get("/api/fee-types")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                                .param("active", "5"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        mockMvc.perform(get("/api/fee-types")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                                .param("sort", "nonExistent,asc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void patchFeeTypeSupportsPartialUpdateActiveToggleAndValidation() throws Exception {
        FeeType first = saveFeeType("Phí dịch vụ", 10000L, CalcMethod.PER_M2, true);
        saveFeeType("Phí quản lý", 7000L, CalcMethod.PER_M2, true);

        // Partial update: only unitPrice and active
        mockMvc.perform(patch("/api/fee-types/" + first.getId())
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                 {
                                                   "unitPrice": 12000,
                                                   "active": false
                                                 }
                                                 """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Phí dịch vụ"))
                .andExpect(jsonPath("$.unitPrice").value(12000))
                .andExpect(jsonPath("$.calcMethod").value("PER_M2"))
                .andExpect(jsonPath("$.isActive").value(false));

        // Partial update: only name (omitting active preserves false, unitPrice preserves 12000)
        mockMvc.perform(patch("/api/fee-types/" + first.getId())
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                 {
                                                   "name": "  Phí dịch vụ mới  "
                                                 }
                                                 """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Phí dịch vụ mới"))
                .andExpect(jsonPath("$.unitPrice").value(12000))
                .andExpect(jsonPath("$.calcMethod").value("PER_M2"))
                .andExpect(jsonPath("$.isActive").value(false));

        // Alias isActive also works as a single-field patch
        mockMvc.perform(patch("/api/fee-types/" + first.getId())
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                 {
                                                   "isActive": true
                                                 }
                                                 """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Phí dịch vụ mới"))
                .andExpect(jsonPath("$.isActive").value(true));

        // Empty body is a no-op
        mockMvc.perform(patch("/api/fee-types/" + first.getId())
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Phí dịch vụ mới"))
                .andExpect(jsonPath("$.unitPrice").value(12000))
                .andExpect(jsonPath("$.calcMethod").value("PER_M2"))
                .andExpect(jsonPath("$.isActive").value(true));

        // Blank name and negative unitPrice fail validation
        mockMvc.perform(patch("/api/fee-types/" + first.getId())
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                 {
                                                   "name": "   ",
                                                   "unitPrice": -100
                                                 }
                                                 """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors", hasSize(2)));

        // Duplicate with another fee type returns 409
        mockMvc.perform(patch("/api/fee-types/" + first.getId())
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                 {
                                                   "name": "phí quản lý"
                                                 }
                                                 """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("FEE_TYPE_EXISTS"))
                .andExpect(jsonPath("$.message").value("Tên loại phí đã tồn tại"));

        // Non-existent fee type returns 404
        mockMvc.perform(patch("/api/fee-types/99999")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                 {
                                                   "name": "Không tồn tại"
                                                 }
                                                 """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Không tìm thấy loại phí với mã 99999"));

        // PUT is no longer supported
        mockMvc.perform(put("/api/fee-types/" + first.getId())
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                 {
                                                   "name": "Phí dịch vụ mới",
                                                   "unitPrice": 12000,
                                                   "calcMethod": "PER_M2"
                                                 }
                                                 """))
                .andExpect(status().isMethodNotAllowed());
    }

    @Test
    void patchFeeTypeBlocksCalcMethodChangeOnceUsedInPeriod() throws Exception {
        FeeType feeType = saveFeeType("Phí vệ sinh", 50000L, CalcMethod.PER_M2, true);

        // Unused fee type: changing calcMethod is allowed
        mockMvc.perform(patch("/api/fee-types/" + feeType.getId())
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                 {
                                                   "calcMethod": "IMPORTED"
                                                 }
                                                 """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.calcMethod").value("IMPORTED"))
                .andExpect(jsonPath("$.unitPrice").value(50000));

        // Assign the fee type to a collection period
        CollectionPeriod period = savePeriod("Tháng 12/2026", PeriodType.MONTHLY, PeriodStatus.DRAFT);
        periodFeeRepository.save(new PeriodFee(period, feeType, 50000L));

        // Changing calcMethod on a used fee type returns 422 USED_FEE_TYPE and leaves record unchanged
        mockMvc.perform(patch("/api/fee-types/" + feeType.getId())
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                 {
                                                   "unitPrice": 60000,
                                                   "calcMethod": "PER_VEHICLE"
                                                 }
                                                 """))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("USED_FEE_TYPE"))
                .andExpect(jsonPath("$.message").value("Không thể thay đổi cách tính phí cho loại phí đã được sử dụng"));

        FeeType persisted = feeTypeRepository.findById(feeType.getId()).orElseThrow();
        assertEquals(CalcMethod.IMPORTED, persisted.getCalcMethod());
        assertEquals(50000L, persisted.getUnitPrice());

        // Sending the same calcMethod with other field changes is allowed
        mockMvc.perform(patch("/api/fee-types/" + feeType.getId())
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                 {
                                                   "unitPrice": 60000,
                                                   "calcMethod": "IMPORTED"
                                                 }
                                                 """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unitPrice").value(60000))
                .andExpect(jsonPath("$.calcMethod").value("IMPORTED"));

        // Updating other fields without calcMethod is allowed
        mockMvc.perform(patch("/api/fee-types/" + feeType.getId())
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                 {
                                                   "name": "Phí vệ sinh định kỳ",
                                                   "active": false
                                                 }
                                                 """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Phí vệ sinh định kỳ"))
                .andExpect(jsonPath("$.calcMethod").value("IMPORTED"))
                .andExpect(jsonPath("$.isActive").value(false));
    }

    @Test
    void staffCannotWriteAndAnonymousCannotRead() throws Exception {
        FeeType existing = saveFeeType("Quỹ từ thiện", 0L, CalcMethod.VOLUNTARY, true);

        mockMvc.perform(get("/api/fee-types"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        mockMvc.perform(post("/api/fee-types")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                 {
                                                   "name": "Phí mới",
                                                   "unitPrice": 5000,
                                                   "calcMethod": "IMPORTED"
                                                 }
                                                 """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mockMvc.perform(patch("/api/fee-types/" + existing.getId())
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                 {
                                                   "name": "Quỹ từ thiện"
                                                 }
                                                 """))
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
