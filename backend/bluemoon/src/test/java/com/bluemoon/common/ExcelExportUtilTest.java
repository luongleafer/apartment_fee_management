package com.bluemoon.common;

import com.bluemoon.common.export.ExcelExportUtil;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ExcelExportUtilTest {

    // 2026-12-09T17:30:00Z is 2026-12-10 00:30:00 in Vietnam: the date differs from UTC on purpose.
    private final Clock vietnamClock = Clock.fixed(Instant.parse("2026-12-09T17:30:00Z"), ZoneId.of("Asia/Ho_Chi_Minh"));

    @Test
    void timestampsFollowTheGivenClockNotTheJvmZone() throws Exception {
        assertEquals("residents_20261210_003000.xlsx", ExcelExportUtil.generateExcelFilename("residents", vietnamClock));

        try (Workbook workbook = ExcelExportUtil.createWorkbook()) {
            Sheet sheet = ExcelExportUtil.createSheet(workbook, "data");
            ExcelExportUtil.createExportInfoRow(sheet, 3, vietnamClock);
            assertEquals("Xuất báo cáo lúc: 10/12/2026 00:30:00", sheet.getRow(1).getCell(0).getStringCellValue());
        }
    }

    @Test
    void singleColumnReportDoesNotMergeCells() throws Exception {
        try (Workbook workbook = ExcelExportUtil.createWorkbook()) {
            Sheet sheet = ExcelExportUtil.createSheet(workbook, "data");
            assertDoesNotThrow(() -> {
                ExcelExportUtil.createReportTitleRow(sheet, "Danh sách", 1);
                ExcelExportUtil.createExportInfoRow(sheet, 1, vietnamClock);
            });
            assertEquals(0, sheet.getNumMergedRegions());
        }
    }
}
