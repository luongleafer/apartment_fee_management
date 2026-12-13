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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApartmentControllerTest {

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

    private String staffToken;
    private String accountantToken;

    @BeforeEach
    void setUp() {
        residenceTestData.clean();
        userAccountRepository.deleteAll();
        UserAccount staff = testUsers.create("staff_apt", Role.STAFF, AccountStatus.ACTIVE, false);
        UserAccount accountant = testUsers.create("acc_apt", Role.ACCOUNTANT, AccountStatus.ACTIVE, false);
        staffToken = testUsers.tokenFor(staff);
        accountantToken = testUsers.tokenFor(accountant);
    }

    @AfterEach
    void tearDown() {
        residenceTestData.clean();
    }

    @Test
    void listReturnsPageWithPrimaryOwner() throws Exception {
        Apartment a301 = saveApartment("301", 3, new BigDecimal("85.00"), ApartmentType.STANDARD, ApartmentStatus.OCCUPIED);
        Apartment a101 = saveApartment("101", 1, new BigDecimal("65.50"), ApartmentType.STANDARD, ApartmentStatus.VACANT);
        Apartment a201 = saveApartment("201", 2, new BigDecimal("75.25"), ApartmentType.STANDARD, ApartmentStatus.VACANT);

        // Ended primary owner and current co-owner must not be returned as primaryOwner
        saveOwner(a101, "Chủ Cũ", "001099000001", "0900000001", true, LocalDate.of(2020, 1, 1), LocalDate.of(2021, 1, 1));
        saveOwner(a101, "Đồng Sở Hữu", "001099000002", "0900000002", false, LocalDate.of(2021, 1, 2), null);
        ApartmentOwner primary101 = saveOwner(a101, "Nguyễn Văn A", "001099000003", "0900000003", true, LocalDate.of(2021, 1, 2), null);
        ApartmentOwner primary201 = saveOwner(a201, "Trần Thị B", "001099000004", "0900000004", true, LocalDate.of(2022, 2, 1), null);
        ApartmentOwner primary301 = saveOwner(a301, "Lê Văn C", "001099000005", "0900000005", true, LocalDate.of(2023, 3, 1), null);

        mockMvc.perform(get("/api/apartments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(3)))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.content[0].id").value(a101.getId()))
                .andExpect(jsonPath("$.content[0].code").value("101"))
                .andExpect(jsonPath("$.content[0].floor").value(1))
                .andExpect(jsonPath("$.content[0].areaM2").value(65.5))
                .andExpect(jsonPath("$.content[0].type").value("STANDARD"))
                .andExpect(jsonPath("$.content[0].status").value("VACANT"))
                .andExpect(jsonPath("$.content[0].primaryOwner.id").value(primary101.getId()))
                .andExpect(jsonPath("$.content[0].primaryOwner.fullName").value("Nguyễn Văn A"))
                .andExpect(jsonPath("$.content[0].primaryOwner.phone").value("0900000003"))
                .andExpect(jsonPath("$.content[1].code").value("201"))
                .andExpect(jsonPath("$.content[1].primaryOwner.id").value(primary201.getId()))
                .andExpect(jsonPath("$.content[1].primaryOwner.fullName").value("Trần Thị B"))
                .andExpect(jsonPath("$.content[2].code").value("301"))
                .andExpect(jsonPath("$.content[2].primaryOwner.id").value(primary301.getId()))
                .andExpect(jsonPath("$.content[2].primaryOwner.fullName").value("Lê Văn C"));
    }

    @Test
    void listFiltersByKeywordFloorStatusType() throws Exception {
        Apartment a201 = saveApartment("201", 2, new BigDecimal("70.00"), ApartmentType.STANDARD, ApartmentStatus.VACANT);
        Apartment a301 = saveApartment("301", 3, new BigDecimal("80.00"), ApartmentType.STANDARD, ApartmentStatus.OCCUPIED);
        Apartment ph01 = saveApartment("PH01", 30, new BigDecimal("150.00"), ApartmentType.PENTHOUSE, ApartmentStatus.VACANT);
        saveOwner(a201, "Chủ 201", null, "0900000011", true, LocalDate.of(2024, 1, 1), null);
        saveOwner(a301, "Chủ 301", null, "0900000012", true, LocalDate.of(2024, 1, 1), null);
        saveOwner(ph01, "Chủ PH01", null, "0900000013", true, LocalDate.of(2024, 1, 1), null);

        mockMvc.perform(get("/api/apartments")
                        .param("keyword", "20")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].code").value("201"));

        mockMvc.perform(get("/api/apartments")
                        .param("keyword", " ph ")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].code").value("PH01"));

        mockMvc.perform(get("/api/apartments")
                        .param("floor", "3")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].code").value("301"));

        mockMvc.perform(get("/api/apartments")
                        .param("type", "PENTHOUSE")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].code").value("PH01"));

        mockMvc.perform(get("/api/apartments")
                        .param("status", "VACANT")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[*].code", contains("201", "PH01")));
    }

    @Test
    void keywordWildcardsAreLiteral() throws Exception {
        Apartment a201 = saveApartment("201", 2, new BigDecimal("70.00"), ApartmentType.STANDARD, ApartmentStatus.VACANT);
        saveOwner(a201, "Chủ 201", null, "0900000021", true, LocalDate.of(2024, 1, 1), null);

        mockMvc.perform(get("/api/apartments")
                        .param("keyword", "%")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)));

        mockMvc.perform(get("/api/apartments")
                        .param("keyword", "_0")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)));

        mockMvc.perform(get("/api/apartments")
                        .param("keyword", "\\2")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)));

        mockMvc.perform(get("/api/apartments")
                        .param("keyword", "  ")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].code").value("201"));
    }

    @Test
    void listRejectsUnknownSort() throws Exception {
        Apartment a201 = saveApartment("201", 2, new BigDecimal("70.00"), ApartmentType.STANDARD, ApartmentStatus.VACANT);
        Apartment a401 = saveApartment("401", 4, new BigDecimal("90.00"), ApartmentType.STANDARD, ApartmentStatus.VACANT);
        Apartment a301 = saveApartment("301", 3, new BigDecimal("60.00"), ApartmentType.STANDARD, ApartmentStatus.VACANT);
        saveOwner(a201, "Chủ 201", null, null, true, LocalDate.of(2024, 1, 1), null);
        saveOwner(a401, "Chủ 401", null, null, true, LocalDate.of(2024, 1, 1), null);
        saveOwner(a301, "Chủ 301", null, null, true, LocalDate.of(2024, 1, 1), null);

        mockMvc.perform(get("/api/apartments")
                        .param("sort", "primaryOwner")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value("Dữ liệu không hợp lệ"));

        mockMvc.perform(get("/api/apartments")
                        .param("sort", "id")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value("Dữ liệu không hợp lệ"));

        mockMvc.perform(get("/api/apartments")
                        .param("sort", "floor,desc")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].code", contains("401", "301", "201")));

        mockMvc.perform(get("/api/apartments")
                        .param("sort", "areaM2,asc")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].code", contains("301", "201", "401")));
    }

    @Test
    void listRejectsIgnoreCaseSortOnNumericFields() throws Exception {
        Apartment a201 = saveApartment("201", 2, new BigDecimal("70.00"), ApartmentType.STANDARD, ApartmentStatus.VACANT);
        Apartment a401 = saveApartment("401", 4, new BigDecimal("90.00"), ApartmentType.STANDARD, ApartmentStatus.VACANT);
        Apartment ph01 = saveApartment("PH01", 30, new BigDecimal("150.00"), ApartmentType.PENTHOUSE, ApartmentStatus.VACANT);
        saveOwner(a201, "Chủ 201", null, null, true, LocalDate.of(2024, 1, 1), null);
        saveOwner(a401, "Chủ 401", null, null, true, LocalDate.of(2024, 1, 1), null);
        saveOwner(ph01, "Chủ PH01", null, null, true, LocalDate.of(2024, 1, 1), null);

        mockMvc.perform(get("/api/apartments")
                        .param("sort", "floor,desc,ignorecase")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value("Dữ liệu không hợp lệ"));

        mockMvc.perform(get("/api/apartments")
                        .param("sort", "areaM2,asc,ignorecase")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value("Dữ liệu không hợp lệ"));

        mockMvc.perform(get("/api/apartments")
                        .param("sort", "code,asc,ignorecase")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].code", contains("201", "401", "PH01")));
    }

    @Test
    void getReturnsCurrentOwnersPrimaryFirst() throws Exception {
        Apartment apartment = saveApartment("1203", 12, new BigDecimal("75.50"), ApartmentType.STANDARD, ApartmentStatus.VACANT);

        // Save ended owner, then co-owner with earlier fromDate, then primary owner with later fromDate
        saveOwner(apartment, "Chủ Cũ", "001099000099", "0900000099", false, LocalDate.of(2019, 1, 1), LocalDate.of(2020, 4, 30));
        ApartmentOwner coOwner = saveOwner(apartment, "Trần Thị B", "001099000002", "0900000002", false, LocalDate.of(2020, 5, 1), null);
        ApartmentOwner primary = saveOwner(apartment, "Nguyễn Văn A", "001099000001", "0900000001", true, LocalDate.of(2021, 6, 1), null);

        mockMvc.perform(get("/api/apartments/{id}", apartment.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(apartment.getId()))
                .andExpect(jsonPath("$.code").value("1203"))
                .andExpect(jsonPath("$.floor").value(12))
                .andExpect(jsonPath("$.areaM2").value(75.5))
                .andExpect(jsonPath("$.type").value("STANDARD"))
                .andExpect(jsonPath("$.status").value("VACANT"))
                .andExpect(jsonPath("$.primaryOwner.id").value(primary.getId()))
                .andExpect(jsonPath("$.primaryOwner.fullName").value("Nguyễn Văn A"))
                .andExpect(jsonPath("$.primaryOwner.phone").value("0900000001"))
                .andExpect(jsonPath("$.currentOwners", hasSize(2)))
                .andExpect(jsonPath("$.currentOwners[0].id").value(primary.getId()))
                .andExpect(jsonPath("$.currentOwners[0].apartmentId").value(apartment.getId()))
                .andExpect(jsonPath("$.currentOwners[0].fullName").value("Nguyễn Văn A"))
                .andExpect(jsonPath("$.currentOwners[0].idNumber").value("001099000001"))
                .andExpect(jsonPath("$.currentOwners[0].phone").value("0900000001"))
                .andExpect(jsonPath("$.currentOwners[0].residentId").value(nullValue()))
                .andExpect(jsonPath("$.currentOwners[0].isPrimary").value(true))
                .andExpect(jsonPath("$.currentOwners[0].primary").doesNotExist())
                .andExpect(jsonPath("$.currentOwners[0].fromDate").value("2021-06-01"))
                .andExpect(jsonPath("$.currentOwners[0].toDate").value(nullValue()))
                .andExpect(jsonPath("$.currentOwners[1].id").value(coOwner.getId()))
                .andExpect(jsonPath("$.currentOwners[1].fullName").value("Trần Thị B"))
                .andExpect(jsonPath("$.currentOwners[1].residentId").value(nullValue()))
                .andExpect(jsonPath("$.currentOwners[1].isPrimary").value(false))
                .andExpect(jsonPath("$.currentOwners[1].fromDate").value("2020-05-01"))
                .andExpect(jsonPath("$.currentOwners[1].toDate").value(nullValue()));
    }

    @Test
    void getUnknownIdReturns404() throws Exception {
        mockMvc.perform(get("/api/apartments/{id}", 999999L)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Không tìm thấy căn hộ"));
    }

    @Test
    void floorsAreDistinctAscending() throws Exception {
        saveApartment("301", 3, new BigDecimal("70.00"), ApartmentType.STANDARD, ApartmentStatus.VACANT);
        saveApartment("201", 2, new BigDecimal("70.00"), ApartmentType.STANDARD, ApartmentStatus.VACANT);
        saveApartment("302", 3, new BigDecimal("75.00"), ApartmentType.STANDARD, ApartmentStatus.VACANT);

        mockMvc.perform(get("/api/apartments/floors")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", contains(2, 3)));
    }

    @Test
    void readRequiresAuthentication() throws Exception {
        Apartment a101 = saveApartment("101", 1, new BigDecimal("70.00"), ApartmentType.STANDARD, ApartmentStatus.VACANT);
        saveOwner(a101, "Chủ 101", null, null, true, LocalDate.of(2024, 1, 1), null);

        mockMvc.perform(get("/api/apartments"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        mockMvc.perform(get("/api/apartments/{id}", a101.getId()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        mockMvc.perform(get("/api/apartments/floors"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        mockMvc.perform(get("/api/apartments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)));

        mockMvc.perform(get("/api/apartments/{id}", a101.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("101"));

        mockMvc.perform(get("/api/apartments/floors")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", contains(1)));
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
}
