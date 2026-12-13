package com.bluemoon.residence;

import com.bluemoon.identity.entity.AccountStatus;
import com.bluemoon.identity.entity.Role;
import com.bluemoon.identity.entity.UserAccount;
import com.bluemoon.identity.repository.UserAccountRepository;
import com.bluemoon.residence.entity.Apartment;
import com.bluemoon.residence.entity.ApartmentOwner;
import com.bluemoon.residence.entity.ApartmentStatus;
import com.bluemoon.residence.entity.ApartmentType;
import com.bluemoon.residence.entity.Household;
import com.bluemoon.residence.repository.ApartmentOwnerRepository;
import com.bluemoon.residence.repository.ApartmentRepository;
import com.bluemoon.residence.repository.HouseholdRepository;
import com.bluemoon.support.ResidenceTestData;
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

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApartmentWriteControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ApartmentRepository apartmentRepository;

    @Autowired
    private ApartmentOwnerRepository apartmentOwnerRepository;

    @Autowired
    private HouseholdRepository householdRepository;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private ResidenceTestData residenceTestData;

    @Autowired
    private TestUsers testUsers;

    private String adminToken;
    private String staffToken;
    private String accountantToken;

    @BeforeEach
    void setUp() {
        residenceTestData.clean();
        userAccountRepository.deleteAll();
        UserAccount admin = testUsers.create("admin_apt_w", Role.ADMIN, AccountStatus.ACTIVE, false);
        UserAccount staff = testUsers.create("staff_apt_w", Role.STAFF, AccountStatus.ACTIVE, false);
        UserAccount accountant = testUsers.create("acc_apt_w", Role.ACCOUNTANT, AccountStatus.ACTIVE, false);
        adminToken = testUsers.tokenFor(admin);
        staffToken = testUsers.tokenFor(staff);
        accountantToken = testUsers.tokenFor(accountant);
    }

    @AfterEach
    void tearDown() {
        residenceTestData.clean();
    }

    @Test
    void createReturns201WithOwners() throws Exception {
        String body = """
                {
                  "code": " 1203 ",
                  "floor": 12,
                  "areaM2": 75.50,
                  "type": "STANDARD",
                  "owners": [
                    {
                      "fullName": " Trần Thị B ",
                      "idNumber": " 001099000002 ",
                      "phone": " 0900000002 ",
                      "isPrimary": false,
                      "fromDate": "2020-05-01"
                    },
                    {
                      "fullName": " Nguyễn Văn A ",
                      "idNumber": "001099000001",
                      "phone": "0900000001",
                      "isPrimary": true,
                      "fromDate": "2021-06-01"
                    }
                  ]
                }
                """;

        mockMvc.perform(post("/api/apartments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.code").value("1203"))
                .andExpect(jsonPath("$.floor").value(12))
                .andExpect(jsonPath("$.areaM2").value(75.5))
                .andExpect(jsonPath("$.type").value("STANDARD"))
                .andExpect(jsonPath("$.status").value("VACANT"))
                .andExpect(jsonPath("$.primaryOwner.fullName").value("Nguyễn Văn A"))
                .andExpect(jsonPath("$.primaryOwner.phone").value("0900000001"))
                .andExpect(jsonPath("$.currentOwners", hasSize(2)))
                .andExpect(jsonPath("$.currentOwners[0].fullName").value("Nguyễn Văn A"))
                .andExpect(jsonPath("$.currentOwners[0].isPrimary").value(true))
                .andExpect(jsonPath("$.currentOwners[0].residentId").value(nullValue()))
                .andExpect(jsonPath("$.currentOwners[0].toDate").value(nullValue()))
                .andExpect(jsonPath("$.currentOwners[1].fullName").value("Trần Thị B"))
                .andExpect(jsonPath("$.currentOwners[1].idNumber").value("001099000002"))
                .andExpect(jsonPath("$.currentOwners[1].phone").value("0900000002"))
                .andExpect(jsonPath("$.currentOwners[1].isPrimary").value(false));

        assertEquals(1, apartmentRepository.count());
        assertEquals(2, apartmentOwnerRepository.count());
    }

    @Test
    void createNormalizesCodeAndRejectsDuplicateIgnoringCase() throws Exception {
        Apartment existing = saveApartment("PH01", 30, new BigDecimal("150.00"), ApartmentType.PENTHOUSE, ApartmentStatus.VACANT);
        saveOwner(existing, "Chủ PH01", null, null, true, LocalDate.of(2020, 1, 1), null);

        String body = """
                {
                  "code": " ph01 ",
                  "floor": 30,
                  "areaM2": 140.00,
                  "type": "PENTHOUSE",
                  "owners": [
                    {
                      "fullName": "Nguyễn Văn A",
                      "idNumber": null,
                      "phone": null,
                      "isPrimary": true,
                      "fromDate": "2024-01-01"
                    }
                  ]
                }
                """;

        mockMvc.perform(post("/api/apartments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"))
                .andExpect(jsonPath("$.message").value("Mã căn hộ đã tồn tại"));

        assertEquals(1, apartmentRepository.count());
        assertEquals(1, apartmentOwnerRepository.count());
    }

    @Test
    void createRequiresExactlyOnePrimaryOwner() throws Exception {
        String zeroPrimary = """
                {
                  "code": "101",
                  "floor": 1,
                  "areaM2": 60.00,
                  "type": "STANDARD",
                  "owners": [
                    {
                      "fullName": "Nguyễn Văn A",
                      "isPrimary": false,
                      "fromDate": "2024-01-01"
                    }
                  ]
                }
                """;

        mockMvc.perform(post("/api/apartments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(zeroPrimary))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_PRIMARY_OWNER"))
                .andExpect(jsonPath("$.message").value("Căn hộ phải có đúng một người đại diện sở hữu"));

        String twoPrimaries = """
                {
                  "code": "101",
                  "floor": 1,
                  "areaM2": 60.00,
                  "type": "STANDARD",
                  "owners": [
                    {
                      "fullName": "Nguyễn Văn A",
                      "isPrimary": true,
                      "fromDate": "2024-01-01"
                    },
                    {
                      "fullName": "Trần Thị B",
                      "isPrimary": true,
                      "fromDate": "2024-01-01"
                    }
                  ]
                }
                """;

        mockMvc.perform(post("/api/apartments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(twoPrimaries))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_PRIMARY_OWNER"))
                .andExpect(jsonPath("$.message").value("Căn hộ phải có đúng một người đại diện sở hữu"));

        assertEquals(0, apartmentRepository.count());
        assertEquals(0, apartmentOwnerRepository.count());
    }

    @Test
    void createValidatesFields() throws Exception {
        // areaM2 = 0, floor = 0, idNumber = "123", phone invalid, type null, fullName blank
        String invalidFields = """
                {
                  "code": "căn1",
                  "floor": 0,
                  "areaM2": 0,
                  "type": null,
                  "owners": [
                    {
                      "fullName": "   ",
                      "idNumber": "123",
                      "phone": "12345",
                      "isPrimary": null,
                      "fromDate": null
                    }
                  ]
                }
                """;

        mockMvc.perform(post("/api/apartments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidFields))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[?(@.field == 'code')].message",
                        contains("Mã căn hộ tối đa 10 ký tự, chỉ gồm chữ không dấu, số và dấu gạch ngang")))
                .andExpect(jsonPath("$.errors[?(@.field == 'floor')].message",
                        contains("Tầng phải lớn hơn hoặc bằng 1")))
                .andExpect(jsonPath("$.errors[?(@.field == 'areaM2')].message",
                        contains("Diện tích phải lớn hơn 0")))
                .andExpect(jsonPath("$.errors[?(@.field == 'type')].message",
                        contains("Vui lòng chọn loại căn hộ")))
                .andExpect(jsonPath("$.errors[?(@.field == 'owners[0].fullName')].message",
                        contains("Không được để trống")))
                .andExpect(jsonPath("$.errors[?(@.field == 'owners[0].idNumber')].message",
                        contains("CCCD phải gồm đúng 12 chữ số")))
                .andExpect(jsonPath("$.errors[?(@.field == 'owners[0].phone')].message",
                        contains("Số điện thoại phải gồm 10 chữ số và bắt đầu bằng số 0")))
                .andExpect(jsonPath("$.errors[?(@.field == 'owners[0].isPrimary')].message",
                        contains("Không được để trống")))
                .andExpect(jsonPath("$.errors[?(@.field == 'owners[0].fromDate')].message",
                        contains("Không được để trống")));

        // areaM2 with too many fraction digits
        String tooManyDigits = """
                {
                  "code": "101",
                  "floor": 1,
                  "areaM2": 75.123,
                  "type": "STANDARD",
                  "owners": [
                    {
                      "fullName": "Nguyễn Văn A",
                      "isPrimary": true,
                      "fromDate": "2024-01-01"
                    }
                  ]
                }
                """;

        mockMvc.perform(post("/api/apartments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(tooManyDigits))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[?(@.field == 'areaM2')].message",
                        contains("Diện tích tối đa 6 chữ số phần nguyên và 2 chữ số thập phân")));

        // owners = []
        String emptyOwners = """
                {
                  "code": "101",
                  "floor": 1,
                  "areaM2": 75.5,
                  "type": "STANDARD",
                  "owners": []
                }
                """;

        mockMvc.perform(post("/api/apartments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(emptyOwners))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[?(@.field == 'owners')].message",
                        contains("Căn hộ phải có ít nhất một chủ sở hữu")));

        // owners = [null] must return 400, not 500
        String nullOwnerElement = """
                {
                  "code": "101",
                  "floor": 1,
                  "areaM2": 75.5,
                  "type": "STANDARD",
                  "owners": [null]
                }
                """;

        mockMvc.perform(post("/api/apartments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(nullOwnerElement))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[?(@.field == 'owners[0]')].message",
                        contains("Không được để trống")));

        // code = "   " -> normalized to null, produces exactly 1 error "Không được để trống"
        String blankCode = """
                {
                  "code": "   ",
                  "floor": 1,
                  "areaM2": 75.5,
                  "type": "STANDARD",
                  "owners": [
                    {
                      "fullName": "Nguyễn Văn A",
                      "isPrimary": true,
                      "fromDate": "2024-01-01"
                    }
                  ]
                }
                """;

        mockMvc.perform(post("/api/apartments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(blankCode))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[?(@.field == 'code')]", hasSize(1)))
                .andExpect(jsonPath("$.errors[?(@.field == 'code')].message",
                        contains("Không được để trống")));

        // idNumber = "  " and phone = "  " -> normalized to null, accepted with 201
        String blankOptionalOwnerFields = """
                {
                  "code": "102",
                  "floor": 1,
                  "areaM2": 65.00,
                  "type": "STANDARD",
                  "owners": [
                    {
                      "fullName": "Nguyễn Văn A",
                      "idNumber": "  ",
                      "phone": "   ",
                      "isPrimary": true,
                      "fromDate": "2024-01-01"
                    }
                  ]
                }
                """;

        mockMvc.perform(post("/api/apartments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(blankOptionalOwnerFields))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.currentOwners[0].idNumber").value(nullValue()))
                .andExpect(jsonPath("$.currentOwners[0].phone").value(nullValue()));

        // Non-ASCII letters whose Locale.ROOT uppercase would become ASCII (e.g. 'ı' -> 'I', 'ſ' -> 'S', 'ﬀ' -> 'FF')
        for (String nonAsciiCode : new String[]{"\u013101", "\u017f1", "\ufb001"}) {
            String nonAsciiBody = """
                    {
                      "code": "%s",
                      "floor": 1,
                      "areaM2": 65.00,
                      "type": "STANDARD",
                      "owners": [
                        {
                          "fullName": "Nguyễn Văn A",
                          "isPrimary": true,
                          "fromDate": "2024-01-01"
                        }
                      ]
                    }
                    """.formatted(nonAsciiCode);

            mockMvc.perform(post("/api/apartments")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(nonAsciiBody))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                    .andExpect(jsonPath("$.errors[?(@.field == 'code')].message",
                            contains("Mã căn hộ tối đa 10 ký tự, chỉ gồm chữ không dấu, số và dấu gạch ngang")));
        }
    }

    @Test
    void updateChangesFieldsButNotStatus() throws Exception {
        Apartment ph01 = saveApartment("PH01", 30, new BigDecimal("150.00"), ApartmentType.PENTHOUSE, ApartmentStatus.OCCUPIED);
        saveOwner(ph01, "Chủ PH01", "001099000010", "0900000010", true, LocalDate.of(2020, 1, 1), null);
        Apartment other = saveApartment("201", 2, new BigDecimal("70.00"), ApartmentType.STANDARD, ApartmentStatus.VACANT);
        saveOwner(other, "Chủ 201", null, null, true, LocalDate.of(2020, 1, 1), null);

        // Update areaM2, floor, type while sending own code in lowercase with spaces
        String updateOwnCode = """
                {
                  "code": " ph01 ",
                  "floor": 29,
                  "areaM2": 160.25,
                  "type": "STANDARD"
                }
                """;

        mockMvc.perform(put("/api/apartments/{id}", ph01.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateOwnCode))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ph01.getId()))
                .andExpect(jsonPath("$.code").value("PH01"))
                .andExpect(jsonPath("$.floor").value(29))
                .andExpect(jsonPath("$.areaM2").value(160.25))
                .andExpect(jsonPath("$.type").value("STANDARD"))
                .andExpect(jsonPath("$.status").value("OCCUPIED"))
                .andExpect(jsonPath("$.primaryOwner.fullName").value("Chủ PH01"))
                .andExpect(jsonPath("$.currentOwners", hasSize(1)));

        Apartment reloaded = apartmentRepository.findById(ph01.getId()).orElseThrow();
        assertEquals("PH01", reloaded.getCode());
        assertEquals(29, reloaded.getFloor());
        assertEquals(0, new BigDecimal("160.25").compareTo(reloaded.getAreaM2()));
        assertEquals(ApartmentType.STANDARD, reloaded.getType());
        assertEquals(ApartmentStatus.OCCUPIED, reloaded.getStatus());

        // Duplicate code of another apartment -> 409
        String duplicateCode = """
                {
                  "code": "201",
                  "floor": 29,
                  "areaM2": 160.25,
                  "type": "STANDARD"
                }
                """;

        mockMvc.perform(put("/api/apartments/{id}", ph01.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(duplicateCode))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"))
                .andExpect(jsonPath("$.message").value("Mã căn hộ đã tồn tại"));

        // Unknown apartment id -> 404
        mockMvc.perform(put("/api/apartments/{id}", 999999L)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateOwnCode))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Không tìm thấy căn hộ"));

        // Validation error on update
        String invalidUpdate = """
                {
                  "code": "  ",
                  "floor": 0,
                  "areaM2": 0,
                  "type": null
                }
                """;

        mockMvc.perform(put("/api/apartments/{id}", ph01.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidUpdate))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[*].field", hasItem("code")))
                .andExpect(jsonPath("$.errors[?(@.field == 'code')]", hasSize(1)))
                .andExpect(jsonPath("$.errors[?(@.field == 'code')].message",
                        contains("Không được để trống")));

        // Non-ASCII code whose uppercase would become ASCII must be rejected on PUT as well
        String nonAsciiUpdate = """
                {
                  "code": "\u013101",
                  "floor": 29,
                  "areaM2": 160.25,
                  "type": "STANDARD"
                }
                """;

        mockMvc.perform(put("/api/apartments/{id}", ph01.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(nonAsciiUpdate))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[?(@.field == 'code')].message",
                        contains("Mã căn hộ tối đa 10 ký tự, chỉ gồm chữ không dấu, số và dấu gạch ngang")));
    }

    @Test
    void deleteFreshApartment() throws Exception {
        Apartment apartment = saveApartment("501", 5, new BigDecimal("70.00"), ApartmentType.STANDARD, ApartmentStatus.VACANT);
        saveOwner(apartment, "Chủ Chính", null, "0900000051", true, LocalDate.of(2024, 1, 1), null);
        saveOwner(apartment, "Đồng Sở Hữu", null, "0900000052", false, LocalDate.of(2024, 1, 1), null);

        mockMvc.perform(delete("/api/apartments/{id}", apartment.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isNoContent());

        assertFalse(apartmentRepository.existsById(apartment.getId()));
        assertEquals(0, apartmentOwnerRepository.count());

        mockMvc.perform(delete("/api/apartments/{id}", 999999L)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Không tìm thấy căn hộ"));
    }

    @Test
    void deleteRejectedWhenApartmentHasHistory() throws Exception {
        // Case 1: Apartment has a moved-out household
        Apartment withHousehold = saveApartment("601", 6, new BigDecimal("70.00"), ApartmentType.STANDARD, ApartmentStatus.VACANT);
        saveOwner(withHousehold, "Chủ 601", null, null, true, LocalDate.of(2020, 1, 1), null);
        saveHousehold(withHousehold, LocalDate.of(2020, 2, 1), LocalDate.of(2021, 2, 1));

        mockMvc.perform(delete("/api/apartments/{id}", withHousehold.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"))
                .andExpect(jsonPath("$.message").value("Căn hộ đã có dữ liệu liên quan, không thể xóa"));

        assertTrue(apartmentRepository.existsById(withHousehold.getId()));
        assertEquals(1, householdRepository.count());
        assertEquals(1, apartmentOwnerRepository.count());

        // Case 2: Apartment has an ended owner (transferred ownership)
        Apartment withEndedOwner = saveApartment("602", 6, new BigDecimal("75.00"), ApartmentType.STANDARD, ApartmentStatus.VACANT);
        saveOwner(withEndedOwner, "Chủ Cũ", null, null, false, LocalDate.of(2020, 1, 1), LocalDate.of(2022, 1, 1));
        saveOwner(withEndedOwner, "Chủ Mới", null, null, true, LocalDate.of(2022, 1, 2), null);

        mockMvc.perform(delete("/api/apartments/{id}", withEndedOwner.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"))
                .andExpect(jsonPath("$.message").value("Căn hộ đã có dữ liệu liên quan, không thể xóa"));

        assertTrue(apartmentRepository.existsById(withEndedOwner.getId()));
        assertEquals(3, apartmentOwnerRepository.count());
    }

    @Test
    void writeRequiresAdminOrStaff() throws Exception {
        Apartment existing = saveApartment("701", 7, new BigDecimal("70.00"), ApartmentType.STANDARD, ApartmentStatus.VACANT);
        saveOwner(existing, "Chủ 701", null, null, true, LocalDate.of(2024, 1, 1), null);

        String createBody = """
                {
                  "code": "702",
                  "floor": 7,
                  "areaM2": 72.00,
                  "type": "STANDARD",
                  "owners": [
                    {
                      "fullName": "Chủ 702",
                      "isPrimary": true,
                      "fromDate": "2024-01-01"
                    }
                  ]
                }
                """;
        String updateBody = """
                {
                  "code": "701",
                  "floor": 7,
                  "areaM2": 71.00,
                  "type": "STANDARD"
                }
                """;

        // Unauthenticated -> 401
        mockMvc.perform(post("/api/apartments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        // ACCOUNTANT -> 403 on POST, PUT, DELETE
        mockMvc.perform(post("/api/apartments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mockMvc.perform(put("/api/apartments/{id}", existing.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mockMvc.perform(delete("/api/apartments/{id}", existing.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        // ADMIN -> 201 on POST, 200 on PUT, 204 on DELETE
        mockMvc.perform(post("/api/apartments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("702"));

        mockMvc.perform(put("/api/apartments/{id}", existing.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.areaM2").value(71.0));

        mockMvc.perform(delete("/api/apartments/{id}", existing.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isNoContent());
    }

    private Apartment saveApartment(
            String code,
            int floor,
            BigDecimal areaM2,
            ApartmentType type,
            ApartmentStatus status
    ) {
        Apartment apartment = new Apartment();
        apartment.setCode(code);
        apartment.setFloor(floor);
        apartment.setAreaM2(areaM2);
        apartment.setType(type);
        apartment.setStatus(status);
        return apartmentRepository.save(apartment);
    }

    private ApartmentOwner saveOwner(
            Apartment apartment,
            String fullName,
            String idNumber,
            String phone,
            boolean primary,
            LocalDate fromDate,
            LocalDate toDate
    ) {
        ApartmentOwner owner = new ApartmentOwner();
        owner.setApartment(apartment);
        owner.setFullName(fullName);
        owner.setIdNumber(idNumber);
        owner.setPhone(phone);
        owner.setPrimary(primary);
        owner.setFromDate(fromDate);
        owner.setToDate(toDate);
        return apartmentOwnerRepository.save(owner);
    }

    private Household saveHousehold(Apartment apartment, LocalDate moveInDate, LocalDate moveOutDate) {
        Household household = new Household();
        household.setApartment(apartment);
        household.setMoveInDate(moveInDate);
        household.setMoveOutDate(moveOutDate);
        return householdRepository.save(household);
    }
}
