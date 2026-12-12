package com.bluemoon.fee;

import com.bluemoon.fee.api.CalcMethod;
import com.bluemoon.fee.entity.FeeType;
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

import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
    private FeeTypeRepository feeTypeRepository;

    private String adminToken;
    private String accountantToken;
    private String staffToken;

    @BeforeEach
    void setUp() {
        periodFeeRepository.deleteAll();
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
                .andExpect(jsonPath("$.message").value("Không tìm thấy loại phí"));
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
    void updateFeeTypeSupportsActiveToggleAndConflictCheck() throws Exception {
        FeeType first = saveFeeType("Phí dịch vụ", 10000L, CalcMethod.PER_M2, true);
        saveFeeType("Phí quản lý", 7000L, CalcMethod.PER_M2, true);

        mockMvc.perform(put("/api/fee-types/" + first.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Phí dịch vụ",
                                  "unitPrice": 12000,
                                  "calcMethod": "PER_M2",
                                  "active": false
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unitPrice").value(12000))
                .andExpect(jsonPath("$.isActive").value(false));

        // Omitting active preserves existing false value
        mockMvc.perform(put("/api/fee-types/" + first.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Phí dịch vụ mới",
                                  "unitPrice": 13000,
                                  "calcMethod": "PER_M2"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Phí dịch vụ mới"))
                .andExpect(jsonPath("$.isActive").value(false));

        // Alias isActive also works
        mockMvc.perform(put("/api/fee-types/" + first.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Phí dịch vụ mới",
                                  "unitPrice": 13000,
                                  "calcMethod": "PER_M2",
                                  "isActive": true
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isActive").value(true));

        // Duplicate with another fee type returns 409
        mockMvc.perform(put("/api/fee-types/" + first.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Phí quản lý",
                                  "unitPrice": 7000,
                                  "calcMethod": "PER_M2"
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("FEE_TYPE_EXISTS"))
                .andExpect(jsonPath("$.message").value("Tên loại phí đã tồn tại"));

        // Non-existent fee type returns 404
        mockMvc.perform(put("/api/fee-types/99999")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Không tồn tại",
                                  "unitPrice": 7000,
                                  "calcMethod": "PER_M2"
                                }
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Không tìm thấy loại phí"));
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
                                  "calcMethod": "FIXED"
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mockMvc.perform(put("/api/fee-types/" + existing.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Quỹ từ thiện",
                                  "unitPrice": 0,
                                  "calcMethod": "VOLUNTARY"
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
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
