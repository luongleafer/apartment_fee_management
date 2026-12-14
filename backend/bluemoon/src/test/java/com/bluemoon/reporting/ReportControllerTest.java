package com.bluemoon.reporting;

import com.bluemoon.billing.entity.FeeObligation;
import com.bluemoon.billing.entity.Payment;
import com.bluemoon.billing.entity.PaymentMethod;
import com.bluemoon.billing.entity.PaymentStatus;
import com.bluemoon.billing.repository.FeeObligationRepository;
import com.bluemoon.billing.repository.PaymentRepository;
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
import com.bluemoon.residence.entity.Apartment;
import com.bluemoon.residence.entity.ApartmentStatus;
import com.bluemoon.residence.entity.ApartmentType;
import com.bluemoon.residence.entity.Household;
import com.bluemoon.residence.repository.ApartmentRepository;
import com.bluemoon.residence.repository.HouseholdRepository;
import com.bluemoon.support.ResidenceTestData;
import com.bluemoon.support.TestUsers;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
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
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesPattern;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ReportControllerTest {

    private static final String XLSX_MEDIA_TYPE =
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private Clock clock;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private FeeObligationRepository feeObligationRepository;

    @Autowired
    private PeriodFeeRepository periodFeeRepository;

    @Autowired
    private CollectionPeriodRepository collectionPeriodRepository;

    @Autowired
    private FeeTypeRepository feeTypeRepository;

    @Autowired
    private ApartmentRepository apartmentRepository;

    @Autowired
    private HouseholdRepository householdRepository;

    @Autowired
    private ResidenceTestData residenceTestData;

    @Autowired
    private TestUsers testUsers;

    private UserAccount admin;
    private UserAccount accountant;
    private UserAccount staff;
    private String adminToken;
    private String accountantToken;
    private String staffToken;

    @BeforeEach
    void setUp() {
        paymentRepository.deleteAll();
        feeObligationRepository.deleteAll();
        periodFeeRepository.deleteAll();
        collectionPeriodRepository.deleteAll();
        feeTypeRepository.deleteAll();
        residenceTestData.clean();
        testUsers.deleteAll();

        admin = testUsers.create("rep_admin", Role.ADMIN, AccountStatus.ACTIVE, false);
        accountant = testUsers.create("rep_accountant", Role.ACCOUNTANT, AccountStatus.ACTIVE, false);
        staff = testUsers.create("rep_staff", Role.STAFF, AccountStatus.ACTIVE, false);

        adminToken = testUsers.tokenFor(admin);
        accountantToken = testUsers.tokenFor(accountant);
        staffToken = testUsers.tokenFor(staff);
    }

    @Test
    void emptyDatabaseReturnsZeroReportsAndValidEmptyExports() throws Exception {
        mockMvc.perform(get("/api/reports/summary")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.periods.total").value(0))
                .andExpect(jsonPath("$.periods.draft").value(0))
                .andExpect(jsonPath("$.periods.open").value(0))
                .andExpect(jsonPath("$.periods.closed").value(0))
                .andExpect(jsonPath("$.obligations.totalCount").value(0))
                .andExpect(jsonPath("$.obligations.totalAmountDue").value(0))
                .andExpect(jsonPath("$.obligations.overdueCount").value(0))
                .andExpect(jsonPath("$.payments.validCount").value(0))
                .andExpect(jsonPath("$.payments.cancelledCount").value(0))
                .andExpect(jsonPath("$.payments.totalAmount").value(0))
                .andExpect(jsonPath("$.payments.mandatoryAmount").value(0))
                .andExpect(jsonPath("$.payments.voluntaryAmount").value(0));

        mockMvc.perform(get("/api/reports/obligations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCount").value(0))
                .andExpect(jsonPath("$.paidCount").value(0))
                .andExpect(jsonPath("$.partialCount").value(0))
                .andExpect(jsonPath("$.unpaidCount").value(0))
                .andExpect(jsonPath("$.overdueCount").value(0))
                .andExpect(jsonPath("$.totalAmountDue").value(0))
                .andExpect(jsonPath("$.totalAmountPaid").value(0))
                .andExpect(jsonPath("$.totalAmountRemaining").value(0))
                .andExpect(jsonPath("$.overdueAmountRemaining").value(0));

        mockMvc.perform(get("/api/reports/payments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentCount").value(0))
                .andExpect(jsonPath("$.paidApartmentCount").value(0))
                .andExpect(jsonPath("$.totalApartments").value(0))
                .andExpect(jsonPath("$.totalAmount").value(0));

        MvcResult obExport = mockMvc.perform(get("/api/reports/obligations/export")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType(XLSX_MEDIA_TYPE))
                .andExpect(header().string(
                        HttpHeaders.CONTENT_DISPOSITION,
                        matchesPattern("attachment; filename=\"obligations_\\d{8}_\\d{6}\\.xlsx\"")
                ))
                .andReturn();

        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(obExport.getResponse().getContentAsByteArray()))) {
            Sheet sheet = wb.getSheet("Công nợ");
            assertNotNull(sheet);
            assertEquals("BÁO CÁO CÔNG NỢ", sheet.getRow(0).getCell(0).getStringCellValue());
            assertEquals("STT", sheet.getRow(2).getCell(0).getStringCellValue());
            Row summaryRow = sheet.getRow(3);
            assertEquals("Tổng cộng", summaryRow.getCell(1).getStringCellValue());
            assertEquals("0 công nợ", summaryRow.getCell(2).getStringCellValue());
            assertEquals(0.0, summaryRow.getCell(6).getNumericCellValue());
            assertEquals(0.0, summaryRow.getCell(8).getNumericCellValue());
            assertEquals("0 quá hạn", summaryRow.getCell(11).getStringCellValue());
        }

        MvcResult payExport = mockMvc.perform(get("/api/reports/payments/export")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType(XLSX_MEDIA_TYPE))
                .andExpect(header().string(
                        HttpHeaders.CONTENT_DISPOSITION,
                        matchesPattern("attachment; filename=\"payments_\\d{8}_\\d{6}\\.xlsx\"")
                ))
                .andReturn();

        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(payExport.getResponse().getContentAsByteArray()))) {
            Sheet sheet = wb.getSheet("Khoản nộp");
            assertNotNull(sheet);
            assertEquals("BÁO CÁO KHOẢN NỘP", sheet.getRow(0).getCell(0).getStringCellValue());
            Row summaryRow = sheet.getRow(3);
            assertEquals("Tổng cộng", summaryRow.getCell(1).getStringCellValue());
            assertEquals("0 khoản nộp", summaryRow.getCell(2).getStringCellValue());
            assertEquals("0/0 căn hộ", summaryRow.getCell(3).getStringCellValue());
            assertEquals(0.0, summaryRow.getCell(4).getNumericCellValue());
        }
    }

    @Test
    void summaryAndObligationAndPaymentReportsMatchBusinessRules() throws Exception {
        Fixture f = seedStandardFixture();

        // All roles can access GET /api/reports/summary
        for (String token : List.of(adminToken, accountantToken, staffToken)) {
            mockMvc.perform(get("/api/reports/summary")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.periods.total").value(4))
                    .andExpect(jsonPath("$.periods.draft").value(1))
                    .andExpect(jsonPath("$.periods.open").value(2))
                    .andExpect(jsonPath("$.periods.closed").value(1))
                    .andExpect(jsonPath("$.obligations.totalCount").value(5))
                    .andExpect(jsonPath("$.obligations.paidCount").value(1))
                    .andExpect(jsonPath("$.obligations.partialCount").value(1))
                    .andExpect(jsonPath("$.obligations.unpaidCount").value(3))
                    .andExpect(jsonPath("$.obligations.overdueCount").value(2))
                    .andExpect(jsonPath("$.obligations.totalAmountDue").value(2900000))
                    .andExpect(jsonPath("$.obligations.totalAmountPaid").value(800000))
                    .andExpect(jsonPath("$.obligations.totalAmountRemaining").value(2100000))
                    .andExpect(jsonPath("$.obligations.overdueAmountRemaining").value(1100000))
                    .andExpect(jsonPath("$.payments.validCount").value(4))
                    .andExpect(jsonPath("$.payments.cancelledCount").value(2))
                    .andExpect(jsonPath("$.payments.totalAmount").value(1550000))
                    .andExpect(jsonPath("$.payments.mandatoryAmount").value(800000))
                    .andExpect(jsonPath("$.payments.voluntaryAmount").value(750000));
        }

        // GET /api/reports/obligations: no filters -> matches summary.obligations
        mockMvc.perform(get("/api/reports/obligations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCount").value(5))
                .andExpect(jsonPath("$.overdueCount").value(2))
                .andExpect(jsonPath("$.totalAmountRemaining").value(2100000))
                .andExpect(jsonPath("$.overdueAmountRemaining").value(1100000));

        // Filter unpaidOnly=true (1 partial + 3 unpaid = 4, excludes paid)
        mockMvc.perform(get("/api/reports/obligations")
                        .param("unpaidOnly", "true")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCount").value(4))
                .andExpect(jsonPath("$.paidCount").value(0))
                .andExpect(jsonPath("$.partialCount").value(1))
                .andExpect(jsonPath("$.unpaidCount").value(3))
                .andExpect(jsonPath("$.overdueCount").value(2))
                .andExpect(jsonPath("$.totalAmountDue").value(2400000))
                .andExpect(jsonPath("$.totalAmountPaid").value(300000))
                .andExpect(jsonPath("$.totalAmountRemaining").value(2100000));

        // Filter overdue=true (only past-due unpaid/partial; excludes paid & due-today & future-due)
        mockMvc.perform(get("/api/reports/obligations")
                        .param("overdue", "true")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCount").value(2))
                .andExpect(jsonPath("$.paidCount").value(0))
                .andExpect(jsonPath("$.partialCount").value(1))
                .andExpect(jsonPath("$.unpaidCount").value(1))
                .andExpect(jsonPath("$.overdueCount").value(2))
                .andExpect(jsonPath("$.totalAmountDue").value(1400000))
                .andExpect(jsonPath("$.totalAmountPaid").value(300000))
                .andExpect(jsonPath("$.totalAmountRemaining").value(1100000))
                .andExpect(jsonPath("$.overdueAmountRemaining").value(1100000));

        // Filter by periodId + feeTypeId + apartmentId + case-insensitive status
        mockMvc.perform(get("/api/reports/obligations")
                        .param("periodId", f.overdueOpenPeriod.getId().toString())
                        .param("feeTypeId", f.serviceFee.getId().toString())
                        .param("apartmentId", f.apt101.getId().toString())
                        .param("status", "paid")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCount").value(1))
                .andExpect(jsonPath("$.paidCount").value(1))
                .andExpect(jsonPath("$.overdueCount").value(0))
                .andExpect(jsonPath("$.totalAmountDue").value(500000))
                .andExpect(jsonPath("$.totalAmountPaid").value(500000))
                .andExpect(jsonPath("$.totalAmountRemaining").value(0));

        // Conflicting filter status=PAID&overdue=true -> zeros (200)
        mockMvc.perform(get("/api/reports/obligations")
                        .param("status", "PAID")
                        .param("overdue", "true")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCount").value(0))
                .andExpect(jsonPath("$.totalAmountDue").value(0));

        // Non-existent periodId -> zeros (200, not 404)
        mockMvc.perform(get("/api/reports/obligations")
                        .param("periodId", "999999")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCount").value(0));

        // GET /api/reports/payments: all valid payments (excludes CANCELLED, distinct apartments = 3 of 3)
        mockMvc.perform(get("/api/reports/payments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentCount").value(4))
                .andExpect(jsonPath("$.paidApartmentCount").value(3))
                .andExpect(jsonPath("$.totalApartments").value(3))
                .andExpect(jsonPath("$.totalAmount").value(1550000));

        // Voluntary campaign report: 2 valid payments by SAME vacant apartment -> paidApartmentCount = 1, totalApartments = 3
        mockMvc.perform(get("/api/reports/payments")
                        .param("periodType", "campaign")
                        .param("feeTypeCalcMethod", "voluntary")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentCount").value(2))
                .andExpect(jsonPath("$.paidApartmentCount").value(1))
                .andExpect(jsonPath("$.totalApartments").value(3))
                .andExpect(jsonPath("$.totalAmount").value(750000));

        // Inclusive paidFrom / paidTo boundaries
        mockMvc.perform(get("/api/reports/payments")
                        .param("paidFrom", "2026-12-05T10:00:00")
                        .param("paidTo", "2026-12-10T14:30:00")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentCount").value(2))
                .andExpect(jsonPath("$.paidApartmentCount").value(2))
                .andExpect(jsonPath("$.totalApartments").value(3))
                .andExpect(jsonPath("$.totalAmount").value(800000));

        // Conflicting periodType + periodId -> 0 payments, totalApartments still 3
        mockMvc.perform(get("/api/reports/payments")
                        .param("periodType", "CAMPAIGN")
                        .param("periodId", f.overdueOpenPeriod.getId().toString())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentCount").value(0))
                .andExpect(jsonPath("$.paidApartmentCount").value(0))
                .andExpect(jsonPath("$.totalApartments").value(3))
                .andExpect(jsonPath("$.totalAmount").value(0));
    }

    @Test
    void exportObligationsBuildsExpectedWorkbookAndRespectsFilters() throws Exception {
        Fixture f = seedStandardFixture();

        // Full export
        MvcResult fullResult = mockMvc.perform(get("/api/reports/obligations/export")
                        .param("format", "XLSX")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType(XLSX_MEDIA_TYPE))
                .andExpect(header().string(
                        HttpHeaders.CONTENT_DISPOSITION,
                        matchesPattern("attachment; filename=\"obligations_\\d{8}_\\d{6}\\.xlsx\"")
                ))
                .andReturn();

        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(fullResult.getResponse().getContentAsByteArray()))) {
            Sheet sheet = wb.getSheet("Công nợ");
            assertNotNull(sheet);
            assertEquals("BÁO CÁO CÔNG NỢ", sheet.getRow(0).getCell(0).getStringCellValue());

            List<String> expectedHeaders = List.of(
                    "STT", "Đợt thu", "Loại phí", "Mã căn", "Đơn giá (VND)", "Số lượng",
                    "Phải thu (VND)", "Đã thu (VND)", "Còn nợ (VND)", "Hạn nộp", "Trạng thái", "Quá hạn"
            );
            Row headerRow = sheet.getRow(2);
            for (int i = 0; i < expectedHeaders.size(); i++) {
                assertEquals(expectedHeaders.get(i), headerRow.getCell(i).getStringCellValue());
            }

            // Row 3: overdueOpenPeriod, apt 101 (PAID, not overdue)
            Row r1 = sheet.getRow(3);
            assertEquals(1.0, r1.getCell(0).getNumericCellValue());
            assertEquals("Tháng 11/2026", r1.getCell(1).getStringCellValue());
            assertEquals("Phí dịch vụ", r1.getCell(2).getStringCellValue());
            assertEquals("101", r1.getCell(3).getStringCellValue());
            assertEquals(10000.0, r1.getCell(4).getNumericCellValue());
            assertEquals(50.0, r1.getCell(5).getNumericCellValue());
            assertEquals("#,##0.00", r1.getCell(5).getCellStyle().getDataFormatString());
            assertEquals(500000.0, r1.getCell(6).getNumericCellValue());
            assertEquals(500000.0, r1.getCell(7).getNumericCellValue());
            assertEquals(0.0, r1.getCell(8).getNumericCellValue());
            assertEquals(
                    f.overdueOpenPeriod.getPaymentDueDate().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")),
                    r1.getCell(9).getStringCellValue()
            );
            assertEquals("Đã nộp đủ", r1.getCell(10).getStringCellValue());
            assertEquals("Không", r1.getCell(11).getStringCellValue());

            // Row 4: overdueOpenPeriod, apt 102 (PARTIAL, overdue)
            Row r2 = sheet.getRow(4);
            assertEquals("102", r2.getCell(3).getStringCellValue());
            assertEquals("Nộp một phần", r2.getCell(10).getStringCellValue());
            assertEquals("Có", r2.getCell(11).getStringCellValue());

            // Summary row at index 3 + 5 = 8
            Row summaryRow = sheet.getRow(8);
            assertEquals("Tổng cộng", summaryRow.getCell(1).getStringCellValue());
            assertEquals("5 công nợ", summaryRow.getCell(2).getStringCellValue());
            assertEquals(2900000.0, summaryRow.getCell(6).getNumericCellValue());
            assertEquals(800000.0, summaryRow.getCell(7).getNumericCellValue());
            assertEquals(2100000.0, summaryRow.getCell(8).getNumericCellValue());
            assertEquals("2 quá hạn", summaryRow.getCell(11).getStringCellValue());
        }

        // Filtered export: overdue=true -> 2 rows
        MvcResult overdueResult = mockMvc.perform(get("/api/reports/obligations/export")
                        .param("overdue", "true")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType(XLSX_MEDIA_TYPE))
                .andReturn();

        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(overdueResult.getResponse().getContentAsByteArray()))) {
            Sheet sheet = wb.getSheet("Công nợ");
            Row summaryRow = sheet.getRow(5); // 3 + 2 rows
            assertEquals("Tổng cộng", summaryRow.getCell(1).getStringCellValue());
            assertEquals("2 công nợ", summaryRow.getCell(2).getStringCellValue());
            assertEquals(1400000.0, summaryRow.getCell(6).getNumericCellValue());
            assertEquals(300000.0, summaryRow.getCell(7).getNumericCellValue());
            assertEquals(1100000.0, summaryRow.getCell(8).getNumericCellValue());
            assertEquals("2 quá hạn", summaryRow.getCell(11).getStringCellValue());
        }
    }

    @Test
    void exportPaymentsExcludesCancelledAndBuildsExpectedWorkbook() throws Exception {
        seedStandardFixture();

        MvcResult result = mockMvc.perform(get("/api/reports/payments/export")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType(XLSX_MEDIA_TYPE))
                .andExpect(header().string(
                        HttpHeaders.CONTENT_DISPOSITION,
                        matchesPattern("attachment; filename=\"payments_\\d{8}_\\d{6}\\.xlsx\"")
                ))
                .andReturn();

        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(result.getResponse().getContentAsByteArray()))) {
            Sheet sheet = wb.getSheet("Khoản nộp");
            assertNotNull(sheet);
            assertEquals("BÁO CÁO KHOẢN NỘP", sheet.getRow(0).getCell(0).getStringCellValue());

            List<String> expectedHeaders = List.of(
                    "STT", "Mã căn", "Đợt thu", "Loại phí", "Số tiền (VND)",
                    "Hình thức", "Người nộp", "Thời điểm nộp", "Người thu", "Ghi chú"
            );
            Row headerRow = sheet.getRow(2);
            for (int i = 0; i < expectedHeaders.size(); i++) {
                assertEquals(expectedHeaders.get(i), headerRow.getCell(i).getStringCellValue());
            }

            // Ordered by apartmentCode ASC (101, 102, 201, 201), paidAt ASC, id ASC; CANCELLED excluded
            Row r1 = sheet.getRow(3);
            assertEquals("101", r1.getCell(1).getStringCellValue());
            assertEquals(500000.0, r1.getCell(4).getNumericCellValue());
            assertEquals("Tiền mặt", r1.getCell(5).getStringCellValue());
            assertEquals("Nguyễn Văn A", r1.getCell(6).getStringCellValue());
            assertEquals("05/12/2026 10:00:00", r1.getCell(7).getStringCellValue());
            assertEquals(accountant.getFullName(), r1.getCell(8).getStringCellValue());
            assertEquals("Thu đủ", r1.getCell(9).getStringCellValue());

            Row r2 = sheet.getRow(4);
            assertEquals("102", r2.getCell(1).getStringCellValue());
            assertEquals(300000.0, r2.getCell(4).getNumericCellValue());
            assertEquals("Chuyển khoản", r2.getCell(5).getStringCellValue());
            assertEquals("", r2.getCell(6).getStringCellValue());
            assertEquals("", r2.getCell(9).getStringCellValue());

            Row r3 = sheet.getRow(5);
            assertEquals("201", r3.getCell(1).getStringCellValue());
            assertEquals(250000.0, r3.getCell(4).getNumericCellValue());

            Row r4 = sheet.getRow(6);
            assertEquals("201", r4.getCell(1).getStringCellValue());
            assertEquals(500000.0, r4.getCell(4).getNumericCellValue());

            // Summary row at index 3 + 4 = 7
            Row summaryRow = sheet.getRow(7);
            assertEquals("Tổng cộng", summaryRow.getCell(1).getStringCellValue());
            assertEquals("4 khoản nộp", summaryRow.getCell(2).getStringCellValue());
            assertEquals("3/3 căn hộ", summaryRow.getCell(3).getStringCellValue());
            assertEquals(1550000.0, summaryRow.getCell(4).getNumericCellValue());
        }

        // Filtered voluntary export -> 2 rows, 1/3 căn hộ, 750,000 VND
        MvcResult voluntaryResult = mockMvc.perform(get("/api/reports/payments/export")
                        .param("feeTypeCalcMethod", "VOLUNTARY")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType(XLSX_MEDIA_TYPE))
                .andReturn();

        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(voluntaryResult.getResponse().getContentAsByteArray()))) {
            Sheet sheet = wb.getSheet("Khoản nộp");
            Row summaryRow = sheet.getRow(5); // 3 + 2 rows
            assertEquals("2 khoản nộp", summaryRow.getCell(2).getStringCellValue());
            assertEquals("1/3 căn hộ", summaryRow.getCell(3).getStringCellValue());
            assertEquals(750000.0, summaryRow.getCell(4).getNumericCellValue());
        }
    }

    @Test
    void validationErrorsAndUnauthorizedAccessFollowApiConventions() throws Exception {
        // Unauthenticated -> 401 on all 5 endpoints
        for (String path : List.of(
                "/api/reports/summary",
                "/api/reports/obligations",
                "/api/reports/obligations/export",
                "/api/reports/payments",
                "/api/reports/payments/export"
        )) {
            mockMvc.perform(get(path))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        }

        // Invalid obligation status -> 400
        mockMvc.perform(get("/api/reports/obligations")
                        .param("status", "INVALID")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        // Invalid boolean -> 400
        mockMvc.perform(get("/api/reports/obligations")
                        .param("overdue", "notabool")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        // Invalid export format -> 400 with field error "format" and JSON content type
        mockMvc.perform(get("/api/reports/obligations/export")
                        .param("format", "csv")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[0].field").value("format"))
                .andExpect(jsonPath("$.errors[0].message").value("Chỉ hỗ trợ định dạng xlsx"));

        mockMvc.perform(get("/api/reports/payments/export")
                        .param("format", "pdf")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[0].field").value("format"))
                .andExpect(jsonPath("$.errors[0].message").value("Chỉ hỗ trợ định dạng xlsx"));

        // Invalid payment enum and date-only timestamp -> 400
        mockMvc.perform(get("/api/reports/payments")
                        .param("periodType", "INVALID")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        mockMvc.perform(get("/api/reports/payments")
                        .param("feeTypeCalcMethod", "INVALID")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        mockMvc.perform(get("/api/reports/payments")
                        .param("paidFrom", "2026-12-01")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        // paidFrom > paidTo -> 422 INVALID_DATE_RANGE on both JSON and export
        mockMvc.perform(get("/api/reports/payments")
                        .param("paidFrom", "2026-12-15T10:00:00")
                        .param("paidTo", "2026-12-10T10:00:00")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_DATE_RANGE"))
                .andExpect(jsonPath("$.message").value("Thời điểm bắt đầu phải trước hoặc bằng thời điểm kết thúc"));

        mockMvc.perform(get("/api/reports/payments/export")
                        .param("paidFrom", "2026-12-15T10:00:00")
                        .param("paidTo", "2026-12-10T10:00:00")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value("INVALID_DATE_RANGE"))
                .andExpect(jsonPath("$.message").value(containsString("Thời điểm bắt đầu")));
    }

    private Fixture seedStandardFixture() {
        LocalDate today = LocalDate.now(clock);

        Apartment apt101 = saveApartment("101", 1, "50.00", ApartmentStatus.OCCUPIED);
        Apartment apt102 = saveApartment("102", 1, "60.00", ApartmentStatus.OCCUPIED);
        Apartment apt201 = saveApartment("201", 2, "80.00", ApartmentStatus.VACANT);

        Household hh101 = saveHousehold(apt101, today.minusMonths(6));
        Household hh102 = saveHousehold(apt102, today.minusMonths(6));

        FeeType serviceFee = saveFeeType("Phí dịch vụ", 10000L, CalcMethod.PER_M2);
        FeeType charityFee = saveFeeType("Quỹ vì người nghèo", 0L, CalcMethod.VOLUNTARY);

        // 4 periods: 2 OPEN (1 past due, 1 due today), 1 CLOSED (past due), 1 DRAFT (future)
        CollectionPeriod overdueOpenPeriod = savePeriod(
                "Tháng 11/2026", PeriodType.MONTHLY,
                today.minusDays(40), today.minusDays(10), today.minusDays(5), PeriodStatus.OPEN
        );
        CollectionPeriod closedPastPeriod = savePeriod(
                "Tháng 10/2026", PeriodType.MONTHLY,
                today.minusDays(70), today.minusDays(40), today.minusDays(35), PeriodStatus.CLOSED
        );
        CollectionPeriod dueTodayCampaign = savePeriod(
                "Quỹ vì người nghèo 2026", PeriodType.CAMPAIGN,
                today.minusDays(10), today, today, PeriodStatus.OPEN
        );
        CollectionPeriod draftPeriod = savePeriod(
                "Nháp tháng sau", PeriodType.MONTHLY,
                today.plusDays(1), today.plusDays(30), today.plusDays(35), PeriodStatus.DRAFT
        );

        attachFee(draftPeriod, serviceFee, 10000L);
        attachFee(overdueOpenPeriod, serviceFee, 10000L);
        attachFee(closedPastPeriod, serviceFee, 10000L);
        attachFee(dueTodayCampaign, serviceFee, 10000L);
        attachFee(dueTodayCampaign, charityFee, 0L);

        // 5 obligations (totalDue = 2,900,000; totalPaid = 800,000; totalRemaining = 2,100,000):
        // 1. PAID in overdueOpenPeriod (NOT overdue) -> due 500k, paid 500k
        FeeObligation obPaid = saveObligation(overdueOpenPeriod, serviceFee, apt101, hh101, 10000L, "50.00", 500000L, 500000L);
        // 2. PARTIAL in overdueOpenPeriod (OVERDUE, remaining 300k) -> due 600k, paid 300k
        FeeObligation obPartialOverdue = saveObligation(overdueOpenPeriod, serviceFee, apt102, hh102, 10000L, "60.00", 600000L, 300000L);
        // 3. UNPAID in closedPastPeriod (OVERDUE, remaining 800k) -> due 800k, paid 0
        saveObligation(closedPastPeriod, serviceFee, apt201, null, 10000L, "80.00", 800000L, 0L);
        // 4. UNPAID in dueTodayCampaign (payment_due_date == today -> NOT overdue!) -> due 500k, paid 0
        saveObligation(dueTodayCampaign, serviceFee, apt101, hh101, 10000L, "50.00", 500000L, 0L);
        // 5. UNPAID in draftPeriod (DRAFT & future -> NOT overdue!) -> due 500k, paid 0
        saveObligation(draftPeriod, serviceFee, apt101, hh101, 10000L, "50.00", 500000L, 0L);

        // 4 VALID payments (total = 1,550,000: mandatory = 800,000, voluntary = 750,000):
        savePayment(
                obPaid.getId(), overdueOpenPeriod.getId(), serviceFee.getId(), apt101.getId(), hh101.getId(),
                500000L, PaymentMethod.CASH, "Thu đủ", "Nguyễn Văn A",
                LocalDateTime.of(2026, 12, 5, 10, 0, 0), accountant.getId(), PaymentStatus.VALID, null
        );
        savePayment(
                obPartialOverdue.getId(), overdueOpenPeriod.getId(), serviceFee.getId(), apt102.getId(), hh102.getId(),
                300000L, PaymentMethod.TRANSFER, null, null,
                LocalDateTime.of(2026, 12, 10, 14, 30, 0), admin.getId(), PaymentStatus.VALID, null
        );
        // Same vacant apartment contributes twice in campaign -> counts as 1 paidApartmentCount
        savePayment(
                null, dueTodayCampaign.getId(), charityFee.getId(), apt201.getId(), null,
                250000L, PaymentMethod.CASH, "Đợt 1", "Chủ căn 201",
                LocalDateTime.of(2026, 12, 12, 9, 0, 0), accountant.getId(), PaymentStatus.VALID, null
        );
        savePayment(
                null, dueTodayCampaign.getId(), charityFee.getId(), apt201.getId(), null,
                500000L, PaymentMethod.TRANSFER, "Đợt 2", "Chủ căn 201",
                LocalDateTime.of(2026, 12, 13, 15, 0, 0), admin.getId(), PaymentStatus.VALID, null
        );

        // 2 CANCELLED payments (must be excluded from amounts, paidApartmentCount, and exports)
        savePayment(
                obPartialOverdue.getId(), overdueOpenPeriod.getId(), serviceFee.getId(), apt102.getId(), hh102.getId(),
                200000L, PaymentMethod.CASH, "Hủy bắt buộc", "Người hủy",
                LocalDateTime.of(2026, 12, 8, 11, 0, 0), accountant.getId(), PaymentStatus.CANCELLED, "Nhập nhầm"
        );
        savePayment(
                null, dueTodayCampaign.getId(), charityFee.getId(), apt101.getId(), hh101.getId(),
                999000L, PaymentMethod.TRANSFER, "Hủy tự nguyện", "Người hủy",
                LocalDateTime.of(2026, 12, 11, 16, 0, 0), admin.getId(), PaymentStatus.CANCELLED, "Hủy giao dịch"
        );

        return new Fixture(apt101, serviceFee, overdueOpenPeriod);
    }

    private Apartment saveApartment(String code, int floor, String areaM2, ApartmentStatus status) {
        Apartment apartment = new Apartment();
        apartment.setCode(code);
        apartment.setFloor(floor);
        apartment.setAreaM2(new BigDecimal(areaM2));
        apartment.setType(ApartmentType.STANDARD);
        apartment.setStatus(status);
        return apartmentRepository.save(apartment);
    }

    private Household saveHousehold(Apartment apartment, LocalDate moveInDate) {
        Household household = new Household();
        household.setApartment(apartment);
        household.setMoveInDate(moveInDate);
        household.setMoveOutDate(null);
        return householdRepository.save(household);
    }

    private FeeType saveFeeType(String name, long unitPrice, CalcMethod calcMethod) {
        FeeType feeType = new FeeType();
        feeType.setName(name);
        feeType.setUnitPrice(unitPrice);
        feeType.setCalcMethod(calcMethod);
        feeType.setActive(true);
        return feeTypeRepository.save(feeType);
    }

    private CollectionPeriod savePeriod(
            String name,
            PeriodType type,
            LocalDate startDate,
            LocalDate endDate,
            LocalDate paymentDueDate,
            PeriodStatus status
    ) {
        CollectionPeriod period = new CollectionPeriod();
        period.setName(name);
        period.setType(type);
        period.setStartDate(startDate);
        period.setEndDate(endDate);
        period.setPaymentDueDate(paymentDueDate);
        period.setStatus(status);
        return collectionPeriodRepository.save(period);
    }

    private void attachFee(CollectionPeriod period, FeeType feeType, long overrideUnitPrice) {
        periodFeeRepository.save(new PeriodFee(period, feeType, overrideUnitPrice));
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

    private void savePayment(
            Long obligationId,
            Long periodId,
            Long feeTypeId,
            Long apartmentId,
            Long householdId,
            long amount,
            PaymentMethod method,
            String note,
            String payerName,
            LocalDateTime paidAt,
            Long collectedBy,
            PaymentStatus status,
            String cancelReason
    ) {
        Payment payment = new Payment();
        payment.setObligationId(obligationId);
        payment.setPeriodId(periodId);
        payment.setFeeTypeId(feeTypeId);
        payment.setApartmentId(apartmentId);
        payment.setHouseholdId(householdId);
        payment.setAmount(amount);
        payment.setMethod(method);
        payment.setNote(note);
        payment.setPayerName(payerName);
        payment.setPaidAt(paidAt);
        payment.setCollectedBy(collectedBy);
        payment.setStatus(status);
        payment.setCancelReason(cancelReason);
        paymentRepository.save(payment);
    }

    private record Fixture(Apartment apt101, FeeType serviceFee, CollectionPeriod overdueOpenPeriod) {
    }
}
