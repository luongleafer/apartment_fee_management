package com.bluemoon.residence;

import com.bluemoon.identity.entity.AccountStatus;
import com.bluemoon.identity.entity.Role;
import com.bluemoon.identity.entity.UserAccount;
import com.bluemoon.identity.repository.UserAccountRepository;
import com.bluemoon.residence.entity.Apartment;
import com.bluemoon.residence.entity.ApartmentOwner;
import com.bluemoon.residence.entity.ApartmentStatus;
import com.bluemoon.residence.entity.ApartmentType;
import com.bluemoon.residence.repository.ApartmentOwnerRepository;
import com.bluemoon.residence.repository.ApartmentRepository;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApartmentOwnerControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ApartmentRepository apartmentRepository;

    @Autowired
    private ApartmentOwnerRepository apartmentOwnerRepository;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private ResidenceTestData residenceTestData;

    @Autowired
    private TestUsers testUsers;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private String adminToken;
    private String staffToken;
    private String accountantToken;

    @BeforeEach
    void setUp() {
        residenceTestData.clean();
        userAccountRepository.deleteAll();
        UserAccount admin = testUsers.create("admin_owner", Role.ADMIN, AccountStatus.ACTIVE, false);
        UserAccount staff = testUsers.create("staff_owner", Role.STAFF, AccountStatus.ACTIVE, false);
        UserAccount accountant = testUsers.create("acc_owner", Role.ACCOUNTANT, AccountStatus.ACTIVE, false);
        adminToken = testUsers.tokenFor(admin);
        staffToken = testUsers.tokenFor(staff);
        accountantToken = testUsers.tokenFor(accountant);
    }

    @AfterEach
    void tearDown() {
        residenceTestData.clean();
    }

    @Test
    void listAllOrCurrentOnly() throws Exception {
        Apartment apartment = saveApartment("1201");
        ApartmentOwner ended = saveOwner(
                apartment, "Chủ Cũ", "001099000001", "0900000001", false,
                LocalDate.of(2020, 1, 1), LocalDate.of(2021, 5, 1)
        );
        ApartmentOwner currentFirst = saveOwner(
                apartment, "Chủ Chính", "001099000002", "0900000002", true,
                LocalDate.of(2021, 5, 2), null
        );
        ApartmentOwner currentSecondSameDate = saveOwner(
                apartment, "Đồng Sở Hữu", "001099000003", "0900000003", false,
                LocalDate.of(2021, 5, 2), null
        );

        // Default: full history, sorted by fromDate desc, then id desc
        mockMvc.perform(get("/api/apartments/{id}/owners", apartment.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].id").value(currentSecondSameDate.getId()))
                .andExpect(jsonPath("$[0].apartmentId").value(apartment.getId()))
                .andExpect(jsonPath("$[0].fullName").value("Đồng Sở Hữu"))
                .andExpect(jsonPath("$[0].residentId").value(nullValue()))
                .andExpect(jsonPath("$[0].isPrimary").value(false))
                .andExpect(jsonPath("$[0].fromDate").value("2021-05-02"))
                .andExpect(jsonPath("$[0].toDate").value(nullValue()))
                .andExpect(jsonPath("$[1].id").value(currentFirst.getId()))
                .andExpect(jsonPath("$[1].isPrimary").value(true))
                .andExpect(jsonPath("$[2].id").value(ended.getId()))
                .andExpect(jsonPath("$[2].fromDate").value("2020-01-01"))
                .andExpect(jsonPath("$[2].toDate").value("2021-05-01"));

        // ?current=true: only to_date IS NULL
        mockMvc.perform(get("/api/apartments/{id}/owners", apartment.getId())
                        .param("current", "true")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(currentSecondSameDate.getId()))
                .andExpect(jsonPath("$[1].id").value(currentFirst.getId()));

        // Unknown apartment -> 404
        mockMvc.perform(get("/api/apartments/{id}/owners", 999999L)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Không tìm thấy căn hộ"));
    }

    @Test
    void unknownIdsReturn404() throws Exception {
        String addBody = """
                {
                  "fullName": "Nguyễn Văn A",
                  "idNumber": "001099000010",
                  "phone": "0900000010",
                  "isPrimary": true,
                  "fromDate": "2025-01-01"
                }
                """;

        mockMvc.perform(post("/api/apartments/{id}/owners", 999999L)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addBody))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Không tìm thấy căn hộ"));

        String updateBody = """
                {
                  "fullName": "Nguyễn Văn A",
                  "idNumber": "001099000010",
                  "phone": "0900000010",
                  "isPrimary": true,
                  "fromDate": "2025-01-01",
                  "toDate": null
                }
                """;

        mockMvc.perform(put("/api/apartment-owners/{id}", 999999L)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Không tìm thấy chủ sở hữu"));
    }

    @Test
    void editPrimaryOwnerDetailsKeepsPrimary() throws Exception {
        Apartment apartment = saveApartment("1202");
        ApartmentOwner primary = saveOwner(
                apartment, "Nguyễn Văn A", "001099000001", "0900000001", true,
                LocalDate.of(2020, 5, 1), null
        );
        ApartmentOwner coOwner = saveOwner(
                apartment, "Trần Thị B", "001099000002", "0900000002", false,
                LocalDate.of(2020, 5, 1), null
        );

        String body = """
                {
                  "fullName": " Nguyễn Văn A Mới ",
                  "idNumber": " 001099000099 ",
                  "phone": " 0912345678 ",
                  "isPrimary": true,
                  "fromDate": "2020-05-01",
                  "toDate": null
                }
                """;

        mockMvc.perform(put("/api/apartment-owners/{id}", primary.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(primary.getId()))
                .andExpect(jsonPath("$.apartmentId").value(apartment.getId()))
                .andExpect(jsonPath("$.fullName").value("Nguyễn Văn A Mới"))
                .andExpect(jsonPath("$.idNumber").value("001099000099"))
                .andExpect(jsonPath("$.phone").value("0912345678"))
                .andExpect(jsonPath("$.residentId").value(nullValue()))
                .andExpect(jsonPath("$.isPrimary").value(true))
                .andExpect(jsonPath("$.fromDate").value("2020-05-01"))
                .andExpect(jsonPath("$.toDate").value(nullValue()));

        ApartmentOwner reloadedPrimary = apartmentOwnerRepository.findById(primary.getId()).orElseThrow();
        ApartmentOwner reloadedCoOwner = apartmentOwnerRepository.findById(coOwner.getId()).orElseThrow();
        assertTrue(reloadedPrimary.isPrimary());
        assertEquals("Nguyễn Văn A Mới", reloadedPrimary.getFullName());
        assertEquals("0912345678", reloadedPrimary.getPhone());
        assertFalse(reloadedCoOwner.isPrimary());
    }

    @Test
    void fixFromDate() throws Exception {
        Apartment apartment = saveApartment("1203");
        ApartmentOwner primary = saveOwner(
                apartment, "Nguyễn Văn A", null, null, true,
                LocalDate.of(2027, 5, 1), null
        );

        String body = """
                {
                  "fullName": "Nguyễn Văn A",
                  "idNumber": null,
                  "phone": null,
                  "isPrimary": true,
                  "fromDate": "2025-05-01",
                  "toDate": null
                }
                """;

        mockMvc.perform(put("/api/apartment-owners/{id}", primary.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fromDate").value("2025-05-01"));

        ApartmentOwner reloaded = apartmentOwnerRepository.findById(primary.getId()).orElseThrow();
        assertEquals(LocalDate.of(2025, 5, 1), reloaded.getFromDate());
    }

    @Test
    void addCoOwnerKeepsPrimary() throws Exception {
        Apartment apartment = saveApartment("1204");
        ApartmentOwner primary = saveOwner(
                apartment, "Chủ Chính", null, "0900000001", true,
                LocalDate.of(2020, 1, 1), null
        );

        String body = """
                {
                  "fullName": " Đồng Sở Hữu ",
                  "idNumber": "001099000022",
                  "phone": "0900000022",
                  "isPrimary": false,
                  "fromDate": "2024-06-01"
                }
                """;

        mockMvc.perform(post("/api/apartments/{id}/owners", apartment.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.apartmentId").value(apartment.getId()))
                .andExpect(jsonPath("$.fullName").value("Đồng Sở Hữu"))
                .andExpect(jsonPath("$.idNumber").value("001099000022"))
                .andExpect(jsonPath("$.phone").value("0900000022"))
                .andExpect(jsonPath("$.residentId").value(nullValue()))
                .andExpect(jsonPath("$.isPrimary").value(false))
                .andExpect(jsonPath("$.fromDate").value("2024-06-01"))
                .andExpect(jsonPath("$.toDate").value(nullValue()));

        ApartmentOwner reloadedPrimary = apartmentOwnerRepository.findById(primary.getId()).orElseThrow();
        assertTrue(reloadedPrimary.isPrimary());
        assertEquals(2, apartmentOwnerRepository.findByApartmentIdAndToDateIsNull(apartment.getId()).size());
    }

    @Test
    void addPrimaryOwnerDemotesPreviousPrimary() throws Exception {
        Apartment apartment = saveApartment("1205");
        ApartmentOwner previousPrimary = saveOwner(
                apartment, "Chủ Cũ", null, null, true,
                LocalDate.of(2020, 1, 1), null
        );
        ApartmentOwner coOwner = saveOwner(
                apartment, "Đồng Sở Hữu", null, null, false,
                LocalDate.of(2021, 1, 1), null
        );

        String body = """
                {
                  "fullName": "Chủ Mới",
                  "idNumber": "001099000033",
                  "phone": "0900000033",
                  "isPrimary": true,
                  "fromDate": "2025-01-01"
                }
                """;

        mockMvc.perform(post("/api/apartments/{id}/owners", apartment.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fullName").value("Chủ Mới"))
                .andExpect(jsonPath("$.isPrimary").value(true));

        List<ApartmentOwner> currentOwners = apartmentOwnerRepository.findByApartmentIdAndToDateIsNull(apartment.getId());
        assertEquals(3, currentOwners.size());
        List<ApartmentOwner> primaries = currentOwners.stream().filter(ApartmentOwner::isPrimary).toList();
        assertEquals(1, primaries.size());
        assertEquals("Chủ Mới", primaries.get(0).getFullName());
        assertFalse(apartmentOwnerRepository.findById(previousPrimary.getId()).orElseThrow().isPrimary());
        assertFalse(apartmentOwnerRepository.findById(coOwner.getId()).orElseThrow().isPrimary());
    }

    @Test
    void transferOwnership() throws Exception {
        Apartment apartment = saveApartment("1206");
        ApartmentOwner oldOwner = saveOwner(
                apartment, "Chủ Cũ", "001099000001", "0900000001", true,
                LocalDate.of(2020, 1, 1), null
        );

        String newOwnerBody = """
                {
                  "fullName": "Chủ Mới",
                  "idNumber": "001099000002",
                  "phone": "0900000002",
                  "isPrimary": true,
                  "fromDate": "2025-02-01"
                }
                """;

        mockMvc.perform(post("/api/apartments/{id}/owners", apartment.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(newOwnerBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.isPrimary").value(true));

        String endOldOwnerBody = """
                {
                  "fullName": "Chủ Cũ",
                  "idNumber": "001099000001",
                  "phone": "0900000001",
                  "isPrimary": false,
                  "fromDate": "2020-01-01",
                  "toDate": "2025-02-01"
                }
                """;

        mockMvc.perform(put("/api/apartment-owners/{id}", oldOwner.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(endOldOwnerBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isPrimary").value(false))
                .andExpect(jsonPath("$.toDate").value("2025-02-01"));

        mockMvc.perform(get("/api/apartments/{id}/owners", apartment.getId())
                        .param("current", "true")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].fullName").value("Chủ Mới"))
                .andExpect(jsonPath("$[0].isPrimary").value(true))
                .andExpect(jsonPath("$[0].toDate").value(nullValue()));
    }

    @Test
    void promoteCoOwnerDemotesPrimary() throws Exception {
        Apartment apartment = saveApartment("1207");
        ApartmentOwner oldPrimary = saveOwner(
                apartment, "Chủ Chính Cũ", null, null, true,
                LocalDate.of(2020, 1, 1), null
        );
        ApartmentOwner coOwner = saveOwner(
                apartment, "Đồng Sở Hữu", null, null, false,
                LocalDate.of(2021, 1, 1), null
        );

        String promoteBody = """
                {
                  "fullName": "Đồng Sở Hữu",
                  "idNumber": null,
                  "phone": "0900000099",
                  "isPrimary": true,
                  "fromDate": "2021-01-01",
                  "toDate": null
                }
                """;

        mockMvc.perform(put("/api/apartment-owners/{id}", coOwner.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(promoteBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(coOwner.getId()))
                .andExpect(jsonPath("$.isPrimary").value(true))
                .andExpect(jsonPath("$.phone").value("0900000099"));

        assertFalse(apartmentOwnerRepository.findById(oldPrimary.getId()).orElseThrow().isPrimary());
        assertTrue(apartmentOwnerRepository.findById(coOwner.getId()).orElseThrow().isPrimary());
    }

    @Test
    void primaryCannotStepDownAlone() throws Exception {
        Apartment apartment = saveApartment("1208");
        ApartmentOwner primary = saveOwner(
                apartment, "Đại Diện", null, null, true,
                LocalDate.of(2020, 1, 1), null
        );
        ApartmentOwner coOwner = saveOwner(
                apartment, "Đồng Sở Hữu", null, null, false,
                LocalDate.of(2021, 1, 1), null
        );

        // 1. Primary tries to step down (isPrimary = false, toDate = null)
        String stepDownBody = """
                {
                  "fullName": "Đại Diện",
                  "idNumber": null,
                  "phone": null,
                  "isPrimary": false,
                  "fromDate": "2020-01-01",
                  "toDate": null
                }
                """;

        mockMvc.perform(put("/api/apartment-owners/{id}", primary.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(stepDownBody))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_PRIMARY_OWNER"))
                .andExpect(jsonPath("$.message").value("Căn hộ phải có đúng một người đại diện sở hữu"));

        // 2. Primary tries to end ownership with toDate (isPrimary = true)
        String endPrimaryKeepingFlag = """
                {
                  "fullName": "Đại Diện",
                  "idNumber": null,
                  "phone": null,
                  "isPrimary": true,
                  "fromDate": "2020-01-01",
                  "toDate": "2025-01-01"
                }
                """;

        mockMvc.perform(put("/api/apartment-owners/{id}", primary.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(endPrimaryKeepingFlag))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_PRIMARY_OWNER"))
                .andExpect(jsonPath("$.message")
                        .value("Hãy chọn người đại diện khác trước khi kết thúc sở hữu của người đại diện"));

        // 3. Primary tries to end ownership with toDate and isPrimary = false
        String endPrimaryClearingFlag = """
                {
                  "fullName": "Đại Diện",
                  "idNumber": null,
                  "phone": null,
                  "isPrimary": false,
                  "fromDate": "2020-01-01",
                  "toDate": "2025-01-01"
                }
                """;

        mockMvc.perform(put("/api/apartment-owners/{id}", primary.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(endPrimaryClearingFlag))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_PRIMARY_OWNER"))
                .andExpect(jsonPath("$.message")
                        .value("Hãy chọn người đại diện khác trước khi kết thúc sở hữu của người đại diện"));

        // 4. Co-owner sent with isPrimary = true AND toDate != null -> must NOT demote current primary
        String promoteAndEndCoOwner = """
                {
                  "fullName": "Đồng Sở Hữu",
                  "idNumber": null,
                  "phone": null,
                  "isPrimary": true,
                  "fromDate": "2021-01-01",
                  "toDate": "2025-01-01"
                }
                """;

        mockMvc.perform(put("/api/apartment-owners/{id}", coOwner.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(promoteAndEndCoOwner))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_PRIMARY_OWNER"))
                .andExpect(jsonPath("$.message")
                        .value("Hãy chọn người đại diện khác trước khi kết thúc sở hữu của người đại diện"));

        // DB must be untouched: apartment still has exactly one primary owner
        ApartmentOwner reloadedPrimary = apartmentOwnerRepository.findById(primary.getId()).orElseThrow();
        ApartmentOwner reloadedCoOwner = apartmentOwnerRepository.findById(coOwner.getId()).orElseThrow();
        assertTrue(reloadedPrimary.isPrimary());
        assertNull(reloadedPrimary.getToDate());
        assertFalse(reloadedCoOwner.isPrimary());
        assertNull(reloadedCoOwner.getToDate());
    }

    @Test
    void endedOwnerIsReadOnly() throws Exception {
        Apartment apartment = saveApartment("1209");
        saveOwner(apartment, "Chủ Hiện Tại", null, null, true, LocalDate.of(2022, 1, 1), null);
        ApartmentOwner endedOwner = saveOwner(
                apartment, "Chủ Đã Kết Thúc", null, null, false,
                LocalDate.of(2020, 1, 1), LocalDate.of(2021, 12, 31)
        );

        // Even when toDate < fromDate, OWNER_ENDED is checked first
        String body = """
                {
                  "fullName": "Tên Mới",
                  "idNumber": null,
                  "phone": null,
                  "isPrimary": false,
                  "fromDate": "2020-06-01",
                  "toDate": "2020-01-01"
                }
                """;

        mockMvc.perform(put("/api/apartment-owners/{id}", endedOwner.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("OWNER_ENDED"))
                .andExpect(jsonPath("$.message").value("Chủ sở hữu này đã kết thúc sở hữu, không thể sửa"));

        ApartmentOwner reloaded = apartmentOwnerRepository.findById(endedOwner.getId()).orElseThrow();
        assertEquals("Chủ Đã Kết Thúc", reloaded.getFullName());
        assertEquals(LocalDate.of(2021, 12, 31), reloaded.getToDate());
    }

    @Test
    void toDateBeforeFromDateRejected() throws Exception {
        Apartment apartment = saveApartment("1210");
        ApartmentOwner primary = saveOwner(
                apartment, "Đại Diện", null, null, true,
                LocalDate.of(2022, 6, 1), null
        );
        ApartmentOwner coOwner = saveOwner(
                apartment, "Đồng Sở Hữu", null, null, false,
                LocalDate.of(2022, 6, 1), null
        );

        // Co-owner: toDate < fromDate -> 422 INVALID_DATE_RANGE
        String invalidRange = """
                {
                  "fullName": "Đồng Sở Hữu",
                  "idNumber": null,
                  "phone": null,
                  "isPrimary": false,
                  "fromDate": "2022-06-01",
                  "toDate": "2022-05-31"
                }
                """;

        mockMvc.perform(put("/api/apartment-owners/{id}", coOwner.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidRange))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_DATE_RANGE"))
                .andExpect(jsonPath("$.message").value("Ngày kết thúc sở hữu phải sau hoặc bằng ngày bắt đầu"));

        // Primary with toDate < fromDate -> INVALID_DATE_RANGE checked before INVALID_PRIMARY_OWNER
        String primaryInvalidRange = """
                {
                  "fullName": "Đại Diện",
                  "idNumber": null,
                  "phone": null,
                  "isPrimary": true,
                  "fromDate": "2022-06-01",
                  "toDate": "2022-05-31"
                }
                """;

        mockMvc.perform(put("/api/apartment-owners/{id}", primary.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(primaryInvalidRange))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_DATE_RANGE"))
                .andExpect(jsonPath("$.message").value("Ngày kết thúc sở hữu phải sau hoặc bằng ngày bắt đầu"));

        // Boundary: toDate == fromDate for co-owner is allowed
        String equalDates = """
                {
                  "fullName": "Đồng Sở Hữu",
                  "idNumber": null,
                  "phone": null,
                  "isPrimary": false,
                  "fromDate": "2022-06-01",
                  "toDate": "2022-06-01"
                }
                """;

        mockMvc.perform(put("/api/apartment-owners/{id}", coOwner.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(equalDates))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.toDate").value("2022-06-01"));
    }

    @Test
    void validatesOwnerRequests() throws Exception {
        Apartment apartment = saveApartment("1211");
        ApartmentOwner primary = saveOwner(
                apartment, "Đại Diện", "001099000001", "0900000001", true,
                LocalDate.of(2020, 1, 1), null
        );

        String invalidUpdate = """
                {
                  "fullName": "   ",
                  "idNumber": "123",
                  "phone": "12345",
                  "isPrimary": null,
                  "fromDate": null,
                  "toDate": null
                }
                """;

        mockMvc.perform(put("/api/apartment-owners/{id}", primary.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidUpdate))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[?(@.field == 'fullName')]", hasSize(1)))
                .andExpect(jsonPath("$.errors[?(@.field == 'fullName')].message",
                        contains("Không được để trống")))
                .andExpect(jsonPath("$.errors[?(@.field == 'idNumber')].message",
                        contains("CCCD phải gồm đúng 12 chữ số")))
                .andExpect(jsonPath("$.errors[?(@.field == 'phone')].message",
                        contains("Số điện thoại phải gồm 10 chữ số và bắt đầu bằng số 0")))
                .andExpect(jsonPath("$.errors[?(@.field == 'isPrimary')].message",
                        contains("Không được để trống")))
                .andExpect(jsonPath("$.errors[?(@.field == 'fromDate')].message",
                        contains("Không được để trống")));

        // Blank optional idNumber and phone normalize to null
        String blankOptionalUpdate = """
                {
                  "fullName": "Đại Diện",
                  "idNumber": "   ",
                  "phone": "   ",
                  "isPrimary": true,
                  "fromDate": "2020-01-01",
                  "toDate": null
                }
                """;

        mockMvc.perform(put("/api/apartment-owners/{id}", primary.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(blankOptionalUpdate))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idNumber").value(nullValue()))
                .andExpect(jsonPath("$.phone").value(nullValue()));
    }

    @Test
    void ownerWriteRequiresAdminOrStaff() throws Exception {
        Apartment apartment = saveApartment("1212");
        ApartmentOwner primary = saveOwner(
                apartment, "Chủ 1212", null, null, true,
                LocalDate.of(2024, 1, 1), null
        );

        String addBody = """
                {
                  "fullName": "Đồng Sở Hữu Mới",
                  "isPrimary": false,
                  "fromDate": "2025-01-01"
                }
                """;

        String updateBody = """
                {
                  "fullName": "Chủ 1212 Cập Nhật",
                  "idNumber": null,
                  "phone": null,
                  "isPrimary": true,
                  "fromDate": "2024-01-01",
                  "toDate": null
                }
                """;

        // Unauthenticated -> 401
        mockMvc.perform(get("/api/apartments/{id}/owners", apartment.getId()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        mockMvc.perform(post("/api/apartments/{id}/owners", apartment.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addBody))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        mockMvc.perform(put("/api/apartment-owners/{id}", primary.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        // ACCOUNTANT: GET -> 200, POST/PUT -> 403
        mockMvc.perform(get("/api/apartments/{id}/owners", apartment.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        mockMvc.perform(post("/api/apartments/{id}/owners", apartment.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addBody))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mockMvc.perform(put("/api/apartment-owners/{id}", primary.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        // ADMIN: POST -> 201, PUT -> 200
        mockMvc.perform(post("/api/apartments/{id}/owners", apartment.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fullName").value("Đồng Sở Hữu Mới"));

        mockMvc.perform(put("/api/apartment-owners/{id}", primary.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Chủ 1212 Cập Nhật"));
    }

    @Test
    void staleOwnerUpdateThrowsOptimisticLockingFailure() throws Exception {
        Apartment apartment = saveApartment("1213");
        ApartmentOwner primaryA = saveOwner(
                apartment, "Chủ Chính A", null, "0900000001", true,
                LocalDate.of(2020, 1, 1), null
        );
        ApartmentOwner coOwnerB = saveOwner(
                apartment, "Đồng Sở Hữu B", null, "0900000002", false,
                LocalDate.of(2021, 1, 1), null
        );

        // T2 loads co-owner B before T1 commits (detached snapshot with isPrimary=false and old version)
        ApartmentOwner staleB = transactionTemplate.execute(status ->
                apartmentOwnerRepository.findById(coOwnerB.getId()).orElseThrow()
        );
        assertFalse(staleB.isPrimary());

        // T1 promotes B to primary (demoting A) and commits
        String promoteBody = """
                {
                  "fullName": "Đồng Sở Hữu B",
                  "idNumber": null,
                  "phone": "0900000002",
                  "isPrimary": true,
                  "fromDate": "2021-01-01",
                  "toDate": null
                }
                """;
        mockMvc.perform(put("/api/apartment-owners/{id}", coOwnerB.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(promoteBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isPrimary").value(true));

        // T2 attempts to save its stale snapshot (phone changed, isPrimary still false) -> must be rejected
        staleB.setPhone("0999999999");
        assertThrows(ObjectOptimisticLockingFailureException.class, () ->
                transactionTemplate.executeWithoutResult(status ->
                        apartmentOwnerRepository.saveAndFlush(staleB)
                )
        );

        // DB keeps T1's commit: B stays primary with original phone, apartment never loses its primary owner
        ApartmentOwner reloadedA = apartmentOwnerRepository.findById(primaryA.getId()).orElseThrow();
        ApartmentOwner reloadedB = apartmentOwnerRepository.findById(coOwnerB.getId()).orElseThrow();
        assertFalse(reloadedA.isPrimary());
        assertTrue(reloadedB.isPrimary());
        assertEquals("0900000002", reloadedB.getPhone());
        assertEquals(1L, reloadedB.getVersion());
    }

    @Test
    void ownerVersionIncrementsOnEachUpdate() throws Exception {
        Apartment apartment = saveApartment("1214");
        ApartmentOwner owner = saveOwner(
                apartment, "Chủ 1214", null, "0900000001", true,
                LocalDate.of(2024, 1, 1), null
        );

        assertEquals(0L, queryOwnerVersion(owner.getId()));
        assertEquals(0L, apartmentOwnerRepository.findById(owner.getId()).orElseThrow().getVersion());

        String firstUpdate = """
                {
                  "fullName": "Chủ 1214",
                  "idNumber": null,
                  "phone": "0900000011",
                  "isPrimary": true,
                  "fromDate": "2024-01-01",
                  "toDate": null
                }
                """;
        mockMvc.perform(put("/api/apartment-owners/{id}", owner.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(firstUpdate))
                .andExpect(status().isOk());
        assertEquals(1L, queryOwnerVersion(owner.getId()));
        assertEquals(1L, apartmentOwnerRepository.findById(owner.getId()).orElseThrow().getVersion());

        String secondUpdate = """
                {
                  "fullName": "Chủ 1214",
                  "idNumber": null,
                  "phone": "0900000022",
                  "isPrimary": true,
                  "fromDate": "2024-01-01",
                  "toDate": null
                }
                """;
        mockMvc.perform(put("/api/apartment-owners/{id}", owner.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(secondUpdate))
                .andExpect(status().isOk());
        assertEquals(2L, queryOwnerVersion(owner.getId()));
        assertEquals(2L, apartmentOwnerRepository.findById(owner.getId()).orElseThrow().getVersion());
    }

    private Long queryOwnerVersion(Long ownerId) {
        return jdbcTemplate.queryForObject(
                "SELECT version FROM apartment_owner WHERE id = ?",
                Long.class,
                ownerId
        );
    }

    private Apartment saveApartment(String code) {
        Apartment apartment = new Apartment();
        apartment.setCode(code);
        apartment.setFloor(12);
        apartment.setAreaM2(new BigDecimal("75.00"));
        apartment.setType(ApartmentType.STANDARD);
        apartment.setStatus(ApartmentStatus.VACANT);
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
}
