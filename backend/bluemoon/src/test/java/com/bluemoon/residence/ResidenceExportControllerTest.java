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
import com.bluemoon.residence.entity.Household;
import com.bluemoon.residence.entity.RelationToHead;
import com.bluemoon.residence.entity.ResidenceType;
import com.bluemoon.residence.entity.Resident;
import com.bluemoon.residence.entity.ResidentStatus;
import com.bluemoon.residence.repository.ApartmentOwnerRepository;
import com.bluemoon.residence.repository.ApartmentRepository;
import com.bluemoon.residence.repository.HouseholdRepository;
import com.bluemoon.residence.repository.ResidentRepository;
import com.bluemoon.residence.repository.TempAbsenceRepository;
import com.bluemoon.residence.repository.TempResidenceRepository;
import com.bluemoon.residence.service.ResidenceExportService;
import com.bluemoon.support.ResidenceTestData;
import com.bluemoon.support.TestUsers;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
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

    private static final DateTimeFormatter DD_MM_YYYY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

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

    private static final List<String> EXPECTED_RESIDENT_HEADERS = List.of(
            "Họ tên",
            "Ngày sinh",
            "Giới tính",
            "CCCD",
            "Mã căn",
            "Chủ hộ",
            "Quan hệ với chủ hộ",
            "Thường trú/Tạm trú",
            "Tạm trú đến",
            "Tạm vắng đến",
            "Trạng thái"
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

    @Autowired
    private Clock clock;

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
            Cell vacantAreaCell = rowVacant.getCell(3);
            assertEquals(CellType.NUMERIC, vacantAreaCell.getCellType());
            assertEquals(120.0, vacantAreaCell.getNumericCellValue(), 0.001);
            assertEquals("#,##0.00", vacantAreaCell.getCellStyle().getDataFormatString());
            assertEquals("Trống", rowVacant.getCell(4).getStringCellValue());
            assertEquals("Trần Chủ 1201", rowVacant.getCell(5).getStringCellValue());
            assertEquals("", rowVacant.getCell(6).getStringCellValue());
            assertEquals(0.0, rowVacant.getCell(7).getNumericCellValue());

            Row rowOccupied = sheet.getRow(4);
            assertEquals("1205", rowOccupied.getCell(0).getStringCellValue());
            assertEquals(12.0, rowOccupied.getCell(1).getNumericCellValue());
            assertEquals("Tiêu chuẩn", rowOccupied.getCell(2).getStringCellValue());
            Cell occupiedAreaCell = rowOccupied.getCell(3);
            assertEquals(CellType.NUMERIC, occupiedAreaCell.getCellType());
            assertEquals(80.5, occupiedAreaCell.getNumericCellValue(), 0.001);
            assertEquals("#,##0.00", occupiedAreaCell.getCellStyle().getDataFormatString());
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
    void apartmentExportAcceptsUppercaseXlsxFormat() throws Exception {
        saveApartment("101", 1, new BigDecimal("70.00"), ApartmentType.STANDARD, ApartmentStatus.VACANT);

        mockMvc.perform(get("/api/apartments/export")
                        .param("format", "XLSX")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType(XLSX_CONTENT_TYPE))
                .andExpect(header().string(
                        HttpHeaders.CONTENT_DISPOSITION,
                        matchesPattern("attachment; filename=\"apartments_\\d{8}_\\d{6}\\.xlsx\"")
                ));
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

    @Test
    void residentExportColumnsAndOrder() throws Exception {
        LocalDate today = LocalDate.now(clock);
        LocalDate tempResidenceTo = today.plusDays(180);
        LocalDate tempAbsenceTo = today.plusDays(30);

        // Insert 1203 before 0901 and CHILD before HEAD to verify sorting
        long apt1203 = residenceTestData.apartment("1203");
        long hh1203 = residenceTestData.household(apt1203, today.minusYears(2), null);
        long residentB = residenceTestData.resident(
                hh1203, "Trần Văn B", LocalDate.of(2010, 8, 25), Gender.FEMALE,
                "001210000102", RelationToHead.CHILD, ResidenceType.TEMPORARY, ResidentStatus.ACTIVE
        );
        residenceTestData.resident(
                hh1203, "Trần Văn A", LocalDate.of(1982, 4, 10), Gender.MALE,
                "001082000101", RelationToHead.HEAD, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );
        // Past + covering temp residence for B: only covering one must appear
        residenceTestData.tempResidence(residentB, today.minusDays(180), today.minusDays(90));
        residenceTestData.tempResidence(residentB, today.minusDays(30), tempResidenceTo);

        long apt0901 = residenceTestData.apartment("0901");
        long hh0901 = residenceTestData.household(apt0901, today.minusYears(1), null);
        long residentC = residenceTestData.resident(
                hh0901, "Lê Văn C", LocalDate.of(1990, 11, 5), Gender.MALE,
                "001090000103", RelationToHead.HEAD, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );
        // Future + covering temp absence for C: only covering one must appear
        residenceTestData.tempAbsence(residentC, today.plusDays(60), today.plusDays(90));
        residenceTestData.tempAbsence(residentC, today.minusDays(5), tempAbsenceTo);

        MvcResult result = mockMvc.perform(get("/api/residents/export")
                        .param("format", "xlsx")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType(XLSX_CONTENT_TYPE))
                .andExpect(header().string(
                        HttpHeaders.CONTENT_DISPOSITION,
                        matchesPattern("attachment; filename=\"residents_\\d{8}_\\d{6}\\.xlsx\"")
                ))
                .andReturn();

        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(result.getResponse().getContentAsByteArray()))) {
            Sheet sheet = workbook.getSheet("Nhân khẩu");
            assertNotNull(sheet, "Expected sheet named 'Nhân khẩu'");

            assertEquals("DANH SÁCH NHÂN KHẨU", sheet.getRow(0).getCell(0).getStringCellValue());
            assertTrue(
                    sheet.getRow(1).getCell(0).getStringCellValue()
                            .matches("Xuất báo cáo lúc: \\d{2}/\\d{2}/\\d{4} \\d{2}:\\d{2}:\\d{2}"),
                    "Row 1 must contain export timestamp"
            );

            Row headerRow = sheet.getRow(2);
            List<String> actualHeaders = new ArrayList<>();
            for (int i = 0; i < EXPECTED_RESIDENT_HEADERS.size(); i++) {
                actualHeaders.add(headerRow.getCell(i).getStringCellValue());
            }
            assertEquals(EXPECTED_RESIDENT_HEADERS, actualHeaders);

            // Exactly 3 rows: C (0901), then A (1203 HEAD), then B (1203 CHILD)
            assertEquals(5, sheet.getLastRowNum());

            Row rowC = sheet.getRow(3);
            assertEquals("Lê Văn C", rowC.getCell(0).getStringCellValue());
            assertEquals("05/11/1990", rowC.getCell(1).getStringCellValue());
            assertEquals("Nam", rowC.getCell(2).getStringCellValue());
            assertEquals("001090000103", rowC.getCell(3).getStringCellValue());
            assertEquals("0901", rowC.getCell(4).getStringCellValue());
            assertEquals("Lê Văn C", rowC.getCell(5).getStringCellValue());
            assertEquals("Chủ hộ", rowC.getCell(6).getStringCellValue());
            assertEquals("Thường trú", rowC.getCell(7).getStringCellValue());
            assertEquals("", rowC.getCell(8).getStringCellValue());
            assertEquals(tempAbsenceTo.format(DD_MM_YYYY), rowC.getCell(9).getStringCellValue());
            assertEquals("Đang ở", rowC.getCell(10).getStringCellValue());

            Row rowA = sheet.getRow(4);
            assertEquals("Trần Văn A", rowA.getCell(0).getStringCellValue());
            assertEquals("10/04/1982", rowA.getCell(1).getStringCellValue());
            assertEquals("Nam", rowA.getCell(2).getStringCellValue());
            assertEquals("001082000101", rowA.getCell(3).getStringCellValue());
            assertEquals("1203", rowA.getCell(4).getStringCellValue());
            assertEquals("Trần Văn A", rowA.getCell(5).getStringCellValue());
            assertEquals("Chủ hộ", rowA.getCell(6).getStringCellValue());
            assertEquals("Thường trú", rowA.getCell(7).getStringCellValue());
            assertEquals("", rowA.getCell(8).getStringCellValue());
            assertEquals("", rowA.getCell(9).getStringCellValue());
            assertEquals("Đang ở", rowA.getCell(10).getStringCellValue());

            Row rowB = sheet.getRow(5);
            assertEquals("Trần Văn B", rowB.getCell(0).getStringCellValue());
            assertEquals("25/08/2010", rowB.getCell(1).getStringCellValue());
            assertEquals("Nữ", rowB.getCell(2).getStringCellValue());
            assertEquals("001210000102", rowB.getCell(3).getStringCellValue());
            assertEquals("1203", rowB.getCell(4).getStringCellValue());
            assertEquals("Trần Văn A", rowB.getCell(5).getStringCellValue());
            assertEquals("Con", rowB.getCell(6).getStringCellValue());
            assertEquals("Tạm trú", rowB.getCell(7).getStringCellValue());
            assertEquals(tempResidenceTo.format(DD_MM_YYYY), rowB.getCell(8).getStringCellValue());
            assertEquals("", rowB.getCell(9).getStringCellValue());
            assertEquals("Đang ở", rowB.getCell(10).getStringCellValue());
        }
    }

    @Test
    void residentExportFiltersLikeListAndHidesInactiveCurrentAbsence() throws Exception {
        LocalDate today = LocalDate.now(clock);

        long apt1001 = residenceTestData.apartment("1001");
        long hh1001 = residenceTestData.household(apt1001, today.minusYears(1), null);
        residenceTestData.resident(
                hh1001, "Nguyễn 50% Tên", LocalDate.of(1990, 1, 1), Gender.MALE,
                "001090000201", RelationToHead.HEAD, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );
        residenceTestData.resident(
                hh1001, "Nguyễn 500 Tên", LocalDate.of(1992, 2, 2), Gender.FEMALE,
                "001092000202", RelationToHead.SPOUSE, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );

        long apt1002 = residenceTestData.apartment("1002");
        long hh1002 = residenceTestData.household(apt1002, today.minusYears(1), null);
        residenceTestData.resident(
                hh1002, "Nguyễn a_b Tên", LocalDate.of(1991, 3, 3), Gender.MALE,
                "001091000203", RelationToHead.HEAD, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );
        residenceTestData.resident(
                hh1002, "Nguyễn axb Tên", LocalDate.of(1993, 4, 4), Gender.FEMALE,
                "001093000204", RelationToHead.SPOUSE, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );

        long apt1003 = residenceTestData.apartment("1003");
        long hh1003Ended = residenceTestData.household(apt1003, today.minusYears(1), today.minusDays(1));
        long movedOutResident = residenceTestData.resident(
                hh1003Ended, "Lê Đã Chuyển", LocalDate.of(1988, 5, 5), Gender.MALE,
                "001088000205", RelationToHead.HEAD, ResidenceType.TEMPORARY, ResidentStatus.MOVED_OUT
        );
        residenceTestData.tempAbsence(movedOutResident, today.minusDays(10), today.plusDays(15));
        residenceTestData.tempResidence(movedOutResident, today.minusDays(10), today.plusDays(30));

        // Literal % in keyword matches only "Nguyễn 50% Tên"
        MvcResult percentResult = mockMvc.perform(get("/api/residents/export")
                        .param("keyword", "50%")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType(XLSX_CONTENT_TYPE))
                .andReturn();

        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(percentResult.getResponse().getContentAsByteArray()))) {
            Sheet sheet = workbook.getSheet("Nhân khẩu");
            assertEquals(3, sheet.getLastRowNum());
            assertEquals("Nguyễn 50% Tên", sheet.getRow(3).getCell(0).getStringCellValue());
        }

        // Literal _ in keyword matches only "Nguyễn a_b Tên"
        MvcResult underscoreResult = mockMvc.perform(get("/api/residents/export")
                        .param("keyword", "a_b")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType(XLSX_CONTENT_TYPE))
                .andReturn();

        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(underscoreResult.getResponse().getContentAsByteArray()))) {
            Sheet sheet = workbook.getSheet("Nhân khẩu");
            assertEquals(3, sheet.getLastRowNum());
            assertEquals("Nguyễn a_b Tên", sheet.getRow(3).getCell(0).getStringCellValue());
        }

        // Filter by householdId matches only hh1002
        MvcResult householdResult = mockMvc.perform(get("/api/residents/export")
                        .param("householdId", String.valueOf(hh1002))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andReturn();

        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(householdResult.getResponse().getContentAsByteArray()))) {
            Sheet sheet = workbook.getSheet("Nhân khẩu");
            assertEquals(4, sheet.getLastRowNum());
            assertEquals("Nguyễn a_b Tên", sheet.getRow(3).getCell(0).getStringCellValue());
            assertEquals("Nguyễn axb Tên", sheet.getRow(4).getCell(0).getStringCellValue());
        }

        // Filter by apartmentId + status + residenceType -> MOVED_OUT hides temp residence/absence and ended household head is blank
        MvcResult movedOutResult = mockMvc.perform(get("/api/residents/export")
                        .param("apartmentId", String.valueOf(apt1003))
                        .param("status", "MOVED_OUT")
                        .param("residenceType", "TEMPORARY")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();

        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(movedOutResult.getResponse().getContentAsByteArray()))) {
            Sheet sheet = workbook.getSheet("Nhân khẩu");
            assertEquals(3, sheet.getLastRowNum());
            Row row = sheet.getRow(3);
            assertEquals("Lê Đã Chuyển", row.getCell(0).getStringCellValue());
            assertEquals("", row.getCell(5).getStringCellValue());
            assertEquals("", row.getCell(8).getStringCellValue());
            assertEquals("", row.getCell(9).getStringCellValue());
            assertEquals("Đã chuyển đi", row.getCell(10).getStringCellValue());
        }
    }

    @Test
    void residentExportSortsVietnameseNamesAndTiesById() throws Exception {
        LocalDate today = LocalDate.now(clock);
        long apt0801 = residenceTestData.apartment("0801");
        long hh0801 = residenceTestData.household(apt0801, today.minusYears(1), null);

        // Insert out of Vietnamese alphabetical order: Em before Đào (UTF-16 puts E < Đ, vi Collator puts Đ < E)
        residenceTestData.resident(
                hh0801, "Nguyễn Em", LocalDate.of(2002, 1, 1), Gender.FEMALE,
                null, RelationToHead.CHILD, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );
        residenceTestData.resident(
                hh0801, "Nguyễn Đào", LocalDate.of(2001, 1, 1), Gender.MALE,
                null, RelationToHead.CHILD, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );
        residenceTestData.resident(
                hh0801, "Nguyễn Ánh", LocalDate.of(2000, 1, 1), Gender.FEMALE,
                "001200000301", RelationToHead.CHILD, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );
        residenceTestData.resident(
                hh0801, "Nguyễn Ánh", LocalDate.of(2003, 1, 1), Gender.FEMALE,
                "001203000302", RelationToHead.CHILD, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );
        residenceTestData.resident(
                hh0801, "Vũ Chủ Hộ", LocalDate.of(1975, 1, 1), Gender.MALE,
                "001075000300", RelationToHead.HEAD, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );

        MvcResult result = mockMvc.perform(get("/api/residents/export")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andReturn();

        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(result.getResponse().getContentAsByteArray()))) {
            Sheet sheet = workbook.getSheet("Nhân khẩu");
            assertEquals(7, sheet.getLastRowNum());
            assertEquals("Vũ Chủ Hộ", sheet.getRow(3).getCell(0).getStringCellValue());
            assertEquals("Nguyễn Ánh", sheet.getRow(4).getCell(0).getStringCellValue());
            assertEquals("001200000301", sheet.getRow(4).getCell(3).getStringCellValue());
            assertEquals("Nguyễn Ánh", sheet.getRow(5).getCell(0).getStringCellValue());
            assertEquals("001203000302", sheet.getRow(5).getCell(3).getStringCellValue());
            assertEquals("Nguyễn Đào", sheet.getRow(6).getCell(0).getStringCellValue());
            assertEquals("Nguyễn Em", sheet.getRow(7).getCell(0).getStringCellValue());
        }
    }

    @Test
    void residentExportGroupsByHouseholdNewestFirst() throws Exception {
        LocalDate today = LocalDate.now(clock);
        long apt1501 = residenceTestData.apartment("1501");

        // Old ended household with alphabetically earlier names so name-only sorting would interleave or invert households
        long oldHousehold = residenceTestData.household(apt1501, today.minusYears(3), today.minusYears(1));
        residenceTestData.resident(
                oldHousehold, "Bình Thành Viên Cũ", LocalDate.of(2011, 5, 1), Gender.FEMALE,
                "001211001502", RelationToHead.CHILD, ResidenceType.PERMANENT, ResidentStatus.MOVED_OUT
        );
        residenceTestData.resident(
                oldHousehold, "An Chủ Hộ Cũ", LocalDate.of(1980, 3, 1), Gender.MALE,
                "001080001501", RelationToHead.HEAD, ResidenceType.PERMANENT, ResidentStatus.MOVED_OUT
        );

        // Current active household with alphabetically later names
        long activeHousehold = residenceTestData.household(apt1501, today.minusMonths(6), null);
        residenceTestData.resident(
                activeHousehold, "Yến Thành Viên Mới", LocalDate.of(2014, 7, 10), Gender.FEMALE,
                "001214001504", RelationToHead.CHILD, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );
        residenceTestData.resident(
                activeHousehold, "Vũ Chủ Hộ Mới", LocalDate.of(1986, 9, 20), Gender.MALE,
                "001086001503", RelationToHead.HEAD, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );

        MvcResult result = mockMvc.perform(get("/api/residents/export")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType(XLSX_CONTENT_TYPE))
                .andReturn();

        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(result.getResponse().getContentAsByteArray()))) {
            Sheet sheet = workbook.getSheet("Nhân khẩu");
            assertEquals(6, sheet.getLastRowNum());
            assertEquals("Vũ Chủ Hộ Mới", sheet.getRow(3).getCell(0).getStringCellValue());
            assertEquals("Yến Thành Viên Mới", sheet.getRow(4).getCell(0).getStringCellValue());
            assertEquals("An Chủ Hộ Cũ", sheet.getRow(5).getCell(0).getStringCellValue());
            assertEquals("Bình Thành Viên Cũ", sheet.getRow(6).getCell(0).getStringCellValue());
        }
    }

    @Test
    void residentExportBreaksSameMoveInDateTieByHouseholdIdDesc() throws Exception {
        LocalDate sameDay = LocalDate.now(clock).minusMonths(2);
        long apt1502 = residenceTestData.apartment("1502");

        // Two households in the same apartment with identical move_in_date: newer household (higher id) must appear first
        long earlierHousehold = residenceTestData.household(apt1502, sameDay, sameDay);
        residenceTestData.resident(
                earlierHousehold, "An Hộ Trước", LocalDate.of(1981, 1, 1), Gender.MALE,
                "001081001511", RelationToHead.HEAD, ResidenceType.PERMANENT, ResidentStatus.MOVED_OUT
        );
        long laterHousehold = residenceTestData.household(apt1502, sameDay, null);
        residenceTestData.resident(
                laterHousehold, "Vũ Hộ Sau", LocalDate.of(1985, 2, 2), Gender.MALE,
                "001085001512", RelationToHead.HEAD, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );

        MvcResult result = mockMvc.perform(get("/api/residents/export")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType(XLSX_CONTENT_TYPE))
                .andReturn();

        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(result.getResponse().getContentAsByteArray()))) {
            Sheet sheet = workbook.getSheet("Nhân khẩu");
            assertEquals(4, sheet.getLastRowNum());
            assertEquals("Vũ Hộ Sau", sheet.getRow(3).getCell(0).getStringCellValue());
            assertEquals("An Hộ Trước", sheet.getRow(4).getCell(0).getStringCellValue());
        }
    }

    @Test
    void residentExportHandlesMissingOptionalFieldsWithoutError() throws Exception {
        LocalDate today = LocalDate.now(clock);
        long apt0701 = residenceTestData.apartment("0701");
        long hhEnded = residenceTestData.household(apt0701, today.minusYears(1), today.minusDays(2));
        residenceTestData.resident(
                hhEnded, "Bé Không CCCD", LocalDate.of(2020, 6, 1), Gender.FEMALE,
                null, RelationToHead.CHILD, ResidenceType.PERMANENT, ResidentStatus.MOVED_OUT
        );

        MvcResult result = mockMvc.perform(get("/api/residents/export")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType(XLSX_CONTENT_TYPE))
                .andReturn();

        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(result.getResponse().getContentAsByteArray()))) {
            Sheet sheet = workbook.getSheet("Nhân khẩu");
            assertEquals(3, sheet.getLastRowNum());
            Row row = sheet.getRow(3);
            assertEquals("Bé Không CCCD", row.getCell(0).getStringCellValue());
            assertEquals("01/06/2020", row.getCell(1).getStringCellValue());
            assertEquals("Nữ", row.getCell(2).getStringCellValue());
            assertEquals("", row.getCell(3).getStringCellValue());
            assertEquals("0701", row.getCell(4).getStringCellValue());
            assertEquals("", row.getCell(5).getStringCellValue());
            assertEquals("Con", row.getCell(6).getStringCellValue());
            assertEquals("Thường trú", row.getCell(7).getStringCellValue());
            assertEquals("", row.getCell(8).getStringCellValue());
            assertEquals("", row.getCell(9).getStringCellValue());
            assertEquals("Đã chuyển đi", row.getCell(10).getStringCellValue());
        }

        // Also verify service-level null safety when dateOfBirth and enum fields are null
        ResidentRepository mockResidentRepo = mock(ResidentRepository.class);
        TempResidenceRepository mockTempResRepo = mock(TempResidenceRepository.class);
        TempAbsenceRepository mockTempAbsRepo = mock(TempAbsenceRepository.class);

        Apartment apt = new Apartment();
        apt.setId(1L);
        apt.setCode("0702");
        Household hh = new Household();
        hh.setId(10L);
        hh.setApartment(apt);
        Resident sparse = new Resident();
        sparse.setId(100L);
        sparse.setHousehold(hh);
        sparse.setFullName("Người Thiếu Dữ Liệu");
        sparse.setDateOfBirth(null);
        sparse.setGender(null);
        sparse.setIdNumber(null);
        sparse.setRelationToHead(null);
        sparse.setResidenceType(null);
        sparse.setStatus(ResidentStatus.ACTIVE);

        when(mockResidentRepo.search(any(), any(), any(), any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(sparse)));
        when(mockResidentRepo.findByHouseholdIdInAndRelationToHeadAndStatus(any(), any(), any()))
                .thenReturn(List.of());
        when(mockTempResRepo.findCoveringForResidents(any(), any()))
                .thenReturn(List.of());
        when(mockTempAbsRepo.findCoveringForResidents(any(), any()))
                .thenReturn(List.of());

        ResidenceExportService isolatedService = new ResidenceExportService(
                mock(ApartmentRepository.class),
                mock(ApartmentOwnerRepository.class),
                mock(HouseholdRepository.class),
                mockResidentRepo,
                mockTempResRepo,
                mockTempAbsRepo,
                clock
        );

        byte[] bytes = isolatedService.exportResidents(null, null, null, null, null);
        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            Sheet sheet = workbook.getSheet("Nhân khẩu");
            assertEquals(3, sheet.getLastRowNum());
            Row row = sheet.getRow(3);
            assertEquals("Người Thiếu Dữ Liệu", row.getCell(0).getStringCellValue());
            assertEquals("", row.getCell(1).getStringCellValue());
            assertEquals("", row.getCell(2).getStringCellValue());
            assertEquals("", row.getCell(3).getStringCellValue());
            assertEquals("0702", row.getCell(4).getStringCellValue());
            assertEquals("", row.getCell(5).getStringCellValue());
            assertEquals("", row.getCell(6).getStringCellValue());
            assertEquals("", row.getCell(7).getStringCellValue());
            assertEquals("", row.getCell(8).getStringCellValue());
            assertEquals("", row.getCell(9).getStringCellValue());
            assertEquals("Đang ở", row.getCell(10).getStringCellValue());
        }
    }

    @Test
    void residentExportEmptyResultStillHasTitleAndHeader() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/residents/export")
                        .param("keyword", "khong_ton_tai")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType(XLSX_CONTENT_TYPE))
                .andExpect(header().string(
                        HttpHeaders.CONTENT_DISPOSITION,
                        matchesPattern("attachment; filename=\"residents_\\d{8}_\\d{6}\\.xlsx\"")
                ))
                .andReturn();

        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(result.getResponse().getContentAsByteArray()))) {
            Sheet sheet = workbook.getSheet("Nhân khẩu");
            assertNotNull(sheet);
            assertEquals("DANH SÁCH NHÂN KHẨU", sheet.getRow(0).getCell(0).getStringCellValue());
            Row headerRow = sheet.getRow(2);
            for (int i = 0; i < EXPECTED_RESIDENT_HEADERS.size(); i++) {
                assertEquals(EXPECTED_RESIDENT_HEADERS.get(i), headerRow.getCell(i).getStringCellValue());
            }
            assertEquals(2, sheet.getLastRowNum());
        }

        // Empty format param defaults to xlsx
        mockMvc.perform(get("/api/residents/export")
                        .param("format", "")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType(XLSX_CONTENT_TYPE));
    }

    @Test
    void residentExportInvalidFormatAndEnumReturnJsonError() throws Exception {
        mockMvc.perform(get("/api/residents/export")
                        .param("format", "pdf")
                        .accept(MediaType.ALL)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors", hasSize(1)))
                .andExpect(jsonPath("$.errors[0].field").value("format"))
                .andExpect(jsonPath("$.errors[0].message").value("Chỉ hỗ trợ định dạng xlsx"));

        mockMvc.perform(get("/api/residents/export")
                        .param("format", "pdf")
                        .accept(MediaType.APPLICATION_JSON)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors", hasSize(1)))
                .andExpect(jsonPath("$.errors[0].field").value("format"))
                .andExpect(jsonPath("$.errors[0].message").value("Chỉ hỗ trợ định dạng xlsx"));

        mockMvc.perform(get("/api/residents/export")
                        .param("status", "FOO")
                        .accept(MediaType.ALL)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value("Dữ liệu không hợp lệ"));

        mockMvc.perform(get("/api/residents/export")
                        .param("status", "FOO")
                        .accept(MediaType.APPLICATION_JSON)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value("Dữ liệu không hợp lệ"));
    }

    @Test
    void residentExportAuthorization() throws Exception {
        mockMvc.perform(get("/api/residents/export")
                        .accept(MediaType.ALL)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mockMvc.perform(get("/api/residents/export")
                        .accept(MediaType.ALL))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        mockMvc.perform(get("/api/residents/export")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType(XLSX_CONTENT_TYPE));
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
