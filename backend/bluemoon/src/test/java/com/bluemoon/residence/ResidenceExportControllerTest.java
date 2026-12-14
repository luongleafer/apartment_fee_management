package com.bluemoon.residence;

import com.bluemoon.identity.entity.AccountStatus;
import com.bluemoon.identity.entity.Role;
import com.bluemoon.identity.entity.UserAccount;
import com.bluemoon.identity.repository.UserAccountRepository;
import com.bluemoon.residence.entity.Apartment;
import com.bluemoon.residence.entity.ApartmentOwner;
import com.bluemoon.residence.entity.ApartmentStatus;
import com.bluemoon.residence.entity.ApartmentType;
import com.bluemoon.residence.entity.Gender;
import com.bluemoon.residence.entity.RelationToHead;
import com.bluemoon.residence.entity.ResidenceType;
import com.bluemoon.residence.entity.ResidentStatus;
import com.bluemoon.residence.repository.ApartmentOwnerRepository;
import com.bluemoon.residence.repository.ApartmentRepository;
import com.bluemoon.support.ResidenceTestData;
import com.bluemoon.support.TestUsers;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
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
import org.springframework.test.web.servlet.MvcResult;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ResidenceExportControllerTest {

    private static final String XLSX_CONTENT_TYPE =
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    private static final List<String> EXPECTED_APARTMENT_HEADERS = List.of(
            "Mã căn",
            "Tầng",
            "Loại",
            "Diện tích (m²)",
            "Trạng thái",
            "Chủ sở hữu đại diện",
            "Chủ hộ",
            "Số nhân khẩu"
    );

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
    private String adminToken;
    private String accountantToken;

    @BeforeEach
    void setUp() {
        residenceTestData.clean();
        userAccountRepository.deleteAll();
        UserAccount staff = testUsers.create("staff_exp", Role.STAFF, AccountStatus.ACTIVE, false);
        UserAccount admin = testUsers.create("admin_exp", Role.ADMIN, AccountStatus.ACTIVE, false);
        UserAccount accountant = testUsers.create("acc_exp", Role.ACCOUNTANT, AccountStatus.ACTIVE, false);
        staffToken = testUsers.tokenFor(staff);
        adminToken = testUsers.tokenFor(admin);
        accountantToken = testUsers.tokenFor(accountant);
    }

    @AfterEach
    void tearDown() {
        residenceTestData.clean();
    }

    @Test
    void apartmentExportHasHeaderAndRowsMatchingFilter() throws Exception {
        // Insert out of code order to confirm ascending code sort
        Apartment occupied1205 = saveApartment(
                "1205", 12, new BigDecimal("80.50"), ApartmentType.STANDARD, ApartmentStatus.OCCUPIED
        );
        Apartment vacant1201 = saveApartment(
                "1201", 12, new BigDecimal("120.00"), ApartmentType.PENTHOUSE, ApartmentStatus.VACANT
        );
        Apartment otherFloor = saveApartment(
                "0901", 9, new BigDecimal("65.00"), ApartmentType.STANDARD, ApartmentStatus.VACANT
        );

        // Ended primary owner and current co-owner must not replace the current primary owner
        saveOwner(occupied1205, "Chủ Cũ 1205", true, LocalDate.of(2020, 1, 1), LocalDate.of(2021, 1, 1));
        saveOwner(occupied1205, "Đồng Sở Hữu 1205", false, LocalDate.of(2021, 1, 2), null);
        saveOwner(occupied1205, "Nguyễn Chủ Sở Hữu", true, LocalDate.of(2021, 1, 2), null);
        saveOwner(vacant1201, "Trần Chủ 1201", true, LocalDate.of(2022, 1, 1), null);
        saveOwner(otherFloor, "Lê Chủ 0901", true, LocalDate.of(2022, 1, 1), null);

        // Active household with 2 ACTIVE residents + 1 MOVED_OUT resident (must count only ACTIVE = 2)
        long activeHouseholdId = residenceTestData.household(
                occupied1205.getId(), LocalDate.of(2024, 1, 1), null
        );
        residenceTestData.resident(
                activeHouseholdId, "Phạm Chủ Hộ", LocalDate.of(1985, 3, 15), Gender.MALE,
                "001085000001", RelationToHead.HEAD, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );
        residenceTestData.resident(
                activeHouseholdId, "Phạm Thành Viên", LocalDate.of(2012, 6, 20), Gender.FEMALE,
                null, RelationToHead.CHILD, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );
        residenceTestData.resident(
                activeHouseholdId, "Phạm Đã Chuyển", LocalDate.of(1990, 8, 1), Gender.MALE,
                "001090000002", RelationToHead.CHILD, ResidenceType.PERMANENT, ResidentStatus.MOVED_OUT
        );

        // Ended household on vacant1201 must not appear as active head or member count
        long endedHouseholdId = residenceTestData.household(
                vacant1201.getId(), LocalDate.of(2022, 1, 1), LocalDate.of(2023, 12, 31)
        );
        residenceTestData.resident(
                endedHouseholdId, "Chủ Hộ Cũ 1201", LocalDate.of(1980, 1, 1), Gender.MALE,
                "001080000003", RelationToHead.HEAD, ResidenceType.PERMANENT, ResidentStatus.MOVED_OUT
        );

        MvcResult result = mockMvc.perform(get("/api/apartments/export")
                        .param("floor", "12")
                        .param("format", "xlsx")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType(XLSX_CONTENT_TYPE))
                .andExpect(header().string(
                        HttpHeaders.CONTENT_DISPOSITION,
                        matchesPattern("attachment; filename=\"apartments_\\d{8}_\\d{6}\\.xlsx\"")
                ))
                .andReturn();

        byte[] body = result.getResponse().getContentAsByteArray();
        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(body))) {
            Sheet sheet = workbook.getSheet("Căn hộ");
            assertNotNull(sheet, "Expected sheet named 'Căn hộ'");

            assertEquals("DANH SÁCH CĂN HỘ", sheet.getRow(0).getCell(0).getStringCellValue());
            assertTrue(
                    sheet.getRow(1).getCell(0).getStringCellValue()
                            .matches("Xuất báo cáo lúc: \\d{2}/\\d{2}/\\d{4} \\d{2}:\\d{2}:\\d{2}"),
                    "Row 1 must contain export timestamp"
            );

            Row headerRow = sheet.getRow(2);
            List<String> actualHeaders = new ArrayList<>();
            for (int i = 0; i < EXPECTED_APARTMENT_HEADERS.size(); i++) {
                actualHeaders.add(headerRow.getCell(i).getStringCellValue());
            }
            assertEquals(EXPECTED_APARTMENT_HEADERS, actualHeaders);

            // Exactly 2 matching rows on floor 12: 1201 then 1205
            assertEquals(4, sheet.getLastRowNum());

            Row rowVacant = sheet.getRow(3);
            assertEquals("1201", rowVacant.getCell(0).getStringCellValue());
            assertEquals(12.0, rowVacant.getCell(1).getNumericCellValue());
            assertEquals("Penthouse", rowVacant.getCell(2).getStringCellValue());
            assertEquals(120.0, rowVacant.getCell(3).getNumericCellValue(), 0.001);
            assertEquals("Trống", rowVacant.getCell(4).getStringCellValue());
            assertEquals("Trần Chủ 1201", rowVacant.getCell(5).getStringCellValue());
            assertEquals("", rowVacant.getCell(6).getStringCellValue());
            assertEquals(0.0, rowVacant.getCell(7).getNumericCellValue());

            Row rowOccupied = sheet.getRow(4);
            assertEquals("1205", rowOccupied.getCell(0).getStringCellValue());
            assertEquals(12.0, rowOccupied.getCell(1).getNumericCellValue());
            assertEquals("Tiêu chuẩn", rowOccupied.getCell(2).getStringCellValue());
            assertEquals(80.5, rowOccupied.getCell(3).getNumericCellValue(), 0.001);
            assertEquals("Đang ở", rowOccupied.getCell(4).getStringCellValue());
            assertEquals("Nguyễn Chủ Sở Hữu", rowOccupied.getCell(5).getStringCellValue());
            assertEquals("Phạm Chủ Hộ", rowOccupied.getCell(6).getStringCellValue());
            assertEquals(2.0, rowOccupied.getCell(7).getNumericCellValue());
        }
    }

    @Test
    void apartmentExportEmptyResultStillHasTitleAndHeader() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/apartments/export")
                        .param("floor", "99")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType(XLSX_CONTENT_TYPE))
                .andReturn();

        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(result.getResponse().getContentAsByteArray()))) {
            Sheet sheet = workbook.getSheet("Căn hộ");
            assertNotNull(sheet);
            assertEquals("DANH SÁCH CĂN HỘ", sheet.getRow(0).getCell(0).getStringCellValue());
            Row headerRow = sheet.getRow(2);
            for (int i = 0; i < EXPECTED_APARTMENT_HEADERS.size(); i++) {
                assertEquals(EXPECTED_APARTMENT_HEADERS.get(i), headerRow.getCell(i).getStringCellValue());
            }
            assertEquals(2, sheet.getLastRowNum());
        }
    }

    @Test
    void apartmentExportFiltersByKeywordStatusAndType() throws Exception {
        Apartment a1 = saveApartment("101", 1, new BigDecimal("70.00"), ApartmentType.STANDARD, ApartmentStatus.VACANT);
        Apartment a2 = saveApartment("PH01", 24, new BigDecimal("180.00"), ApartmentType.PENTHOUSE, ApartmentStatus.VACANT);
        saveOwner(a1, "Chủ 101", true, LocalDate.of(2024, 1, 1), null);
        saveOwner(a2, "Chủ PH01", true, LocalDate.of(2024, 1, 1), null);

        // Literal % in keyword matches nothing
        MvcResult wildcardResult = mockMvc.perform(get("/api/apartments/export")
                        .param("keyword", "%")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType(XLSX_CONTENT_TYPE))
                .andReturn();

        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(wildcardResult.getResponse().getContentAsByteArray()))) {
            assertEquals(2, workbook.getSheet("Căn hộ").getLastRowNum());
        }

        // Filter by keyword + type + status (all vacant -> empty activeHouseholdIds branch)
        MvcResult filteredResult = mockMvc.perform(get("/api/apartments/export")
                        .param("keyword", " ph ")
                        .param("type", "PENTHOUSE")
                        .param("status", "VACANT")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType(XLSX_CONTENT_TYPE))
                .andReturn();

        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(filteredResult.getResponse().getContentAsByteArray()))) {
            Sheet sheet = workbook.getSheet("Căn hộ");
            assertEquals(3, sheet.getLastRowNum());
            assertEquals("PH01", sheet.getRow(3).getCell(0).getStringCellValue());
        }
    }

    @Test
    void formatOmittedDefaultsToXlsx() throws Exception {
        saveApartment("101", 1, new BigDecimal("70.00"), ApartmentType.STANDARD, ApartmentStatus.VACANT);

        mockMvc.perform(get("/api/apartments/export")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType(XLSX_CONTENT_TYPE))
                .andExpect(header().string(
                        HttpHeaders.CONTENT_DISPOSITION,
                        matchesPattern("attachment; filename=\"apartments_\\d{8}_\\d{6}\\.xlsx\"")
                ));

        mockMvc.perform(get("/api/apartments/export")
                        .param("format", "")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType(XLSX_CONTENT_TYPE));
    }

    @Test
    void invalidFormatReturnsJsonError() throws Exception {
        mockMvc.perform(get("/api/apartments/export")
                        .param("format", "pdf")
                        .accept(MediaType.ALL)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors", hasSize(1)))
                .andExpect(jsonPath("$.errors[0].field").value("format"))
                .andExpect(jsonPath("$.errors[0].message").value("Chỉ hỗ trợ định dạng xlsx"));

        mockMvc.perform(get("/api/apartments/export")
                        .param("format", "pdf")
                        .accept(MediaType.APPLICATION_JSON)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors", hasSize(1)))
                .andExpect(jsonPath("$.errors[0].field").value("format"))
                .andExpect(jsonPath("$.errors[0].message").value("Chỉ hỗ trợ định dạng xlsx"));
    }

    @Test
    void invalidEnumFilterReturnsJsonError() throws Exception {
        mockMvc.perform(get("/api/apartments/export")
                        .param("status", "FOO")
                        .accept(MediaType.ALL)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value("Dữ liệu không hợp lệ"));

        mockMvc.perform(get("/api/apartments/export")
                        .param("status", "FOO")
                        .accept(MediaType.APPLICATION_JSON)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value("Dữ liệu không hợp lệ"));
    }

    @Test
    void accountantForbidden() throws Exception {
        mockMvc.perform(get("/api/apartments/export")
                        .accept(MediaType.ALL)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mockMvc.perform(get("/api/apartments/export")
                        .accept(MediaType.ALL))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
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
            boolean primary,
            LocalDate fromDate,
            LocalDate toDate
    ) {
        ApartmentOwner owner = new ApartmentOwner();
        owner.setApartment(apartment);
        owner.setFullName(fullName);
        owner.setPrimary(primary);
        owner.setFromDate(fromDate);
        owner.setToDate(toDate);
        return apartmentOwnerRepository.save(owner);
    }
}
