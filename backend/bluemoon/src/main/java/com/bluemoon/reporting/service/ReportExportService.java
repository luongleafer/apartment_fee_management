package com.bluemoon.reporting.service;

import com.bluemoon.common.export.ExcelExportUtil;
import com.bluemoon.fee.api.CalcMethod;
import com.bluemoon.fee.api.PeriodType;
import com.bluemoon.reporting.dto.ObligationFilterStatus;
import com.bluemoon.reporting.dto.ObligationReportRow;
import com.bluemoon.reporting.dto.PaymentReportRow;
import com.bluemoon.reporting.repository.ReportQueryRepository;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.DataFormat;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Generates {@code .xlsx} workbooks for obligation and valid payment reports via {@link ExcelExportUtil}.
 */
@Service
public class ReportExportService {

    private static final String OBLIGATION_SHEET_NAME = "Công nợ";
    private static final String OBLIGATION_REPORT_TITLE = "BÁO CÁO CÔNG NỢ";
    private static final String PAYMENT_SHEET_NAME = "Khoản nộp";
    private static final String PAYMENT_REPORT_TITLE = "BÁO CÁO KHOẢN NỘP";

    private static final int HEADER_ROW_INDEX = 2;
    private static final int DATA_START_ROW_INDEX = 3;
    private static final int OBLIGATION_QUANTITY_COLUMN_INDEX = 5;

    private static final List<String> OBLIGATION_HEADERS = List.of(
            "STT",
            "Đợt thu",
            "Loại phí",
            "Mã căn",
            "Đơn giá (VND)",
            "Số lượng",
            "Phải thu (VND)",
            "Đã thu (VND)",
            "Còn nợ (VND)",
            "Hạn nộp",
            "Trạng thái",
            "Quá hạn"
    );

    private static final List<String> PAYMENT_HEADERS = List.of(
            "STT",
            "Mã căn",
            "Đợt thu",
            "Loại phí",
            "Số tiền (VND)",
            "Hình thức",
            "Người nộp",
            "Thời điểm nộp",
            "Người thu",
            "Ghi chú"
    );

    private final ReportQueryRepository repository;
    private final Clock clock;

    public ReportExportService(ReportQueryRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public byte[] exportObligations(
            Long periodId,
            Long feeTypeId,
            Long apartmentId,
            ObligationFilterStatus status,
            boolean unpaidOnly,
            boolean overdue
    ) {
        LocalDate today = LocalDate.now(clock);
        List<ObligationReportRow> rows = repository.queryObligationRows(
                periodId, feeTypeId, apartmentId, status, unpaidOnly, overdue, today
        );

        long totalAmountDue = 0L;
        long totalAmountPaid = 0L;
        long totalAmountRemaining = 0L;
        long overdueCount = 0L;

        List<List<Object>> tableData = new ArrayList<>(rows.size());
        for (int i = 0; i < rows.size(); i++) {
            ObligationReportRow row = rows.get(i);
            long remaining = row.amountRemaining();
            boolean rowOverdue = row.isOverdue(today);

            totalAmountDue += row.amountDue();
            totalAmountPaid += row.amountPaid();
            totalAmountRemaining += remaining;
            if (rowOverdue) {
                overdueCount++;
            }

            tableData.add(List.of(
                    i + 1,
                    nullToEmpty(row.periodName()),
                    nullToEmpty(row.feeTypeName()),
                    nullToEmpty(row.apartmentCode()),
                    row.unitPrice(),
                    row.quantity(),
                    row.amountDue(),
                    row.amountPaid(),
                    remaining,
                    row.paymentDueDate(),
                    formatObligationStatus(row.computeStatus()),
                    rowOverdue ? "Có" : "Không"
            ));
        }

        try (Workbook workbook = ExcelExportUtil.createWorkbook()) {
            Sheet sheet = ExcelExportUtil.createSheet(workbook, OBLIGATION_SHEET_NAME);
            int columnCount = OBLIGATION_HEADERS.size();

            ExcelExportUtil.createReportTitleRow(sheet, OBLIGATION_REPORT_TITLE, columnCount);
            ExcelExportUtil.createExportInfoRow(sheet, columnCount, clock);
            ExcelExportUtil.createHeaderRow(sheet, OBLIGATION_HEADERS, HEADER_ROW_INDEX);
            ExcelExportUtil.createDataRows(sheet, tableData, DATA_START_ROW_INDEX);

            applyDecimalStyle(workbook, sheet, DATA_START_ROW_INDEX, rows.size(), OBLIGATION_QUANTITY_COLUMN_INDEX);

            int summaryRowIndex = DATA_START_ROW_INDEX + rows.size();
            writeObligationSummaryRow(
                    workbook,
                    sheet,
                    summaryRowIndex,
                    rows.size(),
                    totalAmountDue,
                    totalAmountPaid,
                    totalAmountRemaining,
                    overdueCount
            );

            ExcelExportUtil.autoSizeColumns(sheet, columnCount);
            return writeToBytes(workbook);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to generate obligations Excel report", e);
        }
    }

    @Transactional(readOnly = true)
    public byte[] exportPayments(
            Long periodId,
            PeriodType periodType,
            Long feeTypeId,
            CalcMethod feeTypeCalcMethod,
            LocalDateTime paidFrom,
            LocalDateTime paidTo,
            Long apartmentId
    ) {
        ReportService.validateDateRange(paidFrom, paidTo);

        List<PaymentReportRow> rows = repository.queryValidPaymentRows(
                periodId, periodType, feeTypeId, feeTypeCalcMethod, paidFrom, paidTo, apartmentId
        );
        long totalApartments = repository.countAllApartments();

        long totalAmount = 0L;
        Set<Long> paidApartmentIds = new HashSet<>();
        List<List<Object>> tableData = new ArrayList<>(rows.size());
        for (int i = 0; i < rows.size(); i++) {
            PaymentReportRow row = rows.get(i);
            totalAmount += row.amount();
            paidApartmentIds.add(row.apartmentId());

            tableData.add(List.of(
                    i + 1,
                    nullToEmpty(row.apartmentCode()),
                    nullToEmpty(row.periodName()),
                    nullToEmpty(row.feeTypeName()),
                    row.amount(),
                    formatPaymentMethod(row.method()),
                    nullToEmpty(row.payerName()),
                    row.paidAt(),
                    nullToEmpty(row.collectorName()),
                    nullToEmpty(row.note())
            ));
        }

        try (Workbook workbook = ExcelExportUtil.createWorkbook()) {
            Sheet sheet = ExcelExportUtil.createSheet(workbook, PAYMENT_SHEET_NAME);
            int columnCount = PAYMENT_HEADERS.size();

            ExcelExportUtil.createReportTitleRow(sheet, PAYMENT_REPORT_TITLE, columnCount);
            ExcelExportUtil.createExportInfoRow(sheet, columnCount, clock);
            ExcelExportUtil.createHeaderRow(sheet, PAYMENT_HEADERS, HEADER_ROW_INDEX);
            ExcelExportUtil.createDataRows(sheet, tableData, DATA_START_ROW_INDEX);

            int summaryRowIndex = DATA_START_ROW_INDEX + rows.size();
            writePaymentSummaryRow(
                    workbook,
                    sheet,
                    summaryRowIndex,
                    rows.size(),
                    paidApartmentIds.size(),
                    totalApartments,
                    totalAmount
            );

            ExcelExportUtil.autoSizeColumns(sheet, columnCount);
            return writeToBytes(workbook);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to generate payments Excel report", e);
        }
    }

    private static void applyDecimalStyle(
            Workbook workbook,
            Sheet sheet,
            int startRowIndex,
            int rowCount,
            int columnIndex
    ) {
        if (rowCount == 0) {
            return;
        }
        CellStyle decimalStyle = createBorderedStyle(workbook);
        decimalStyle.setAlignment(HorizontalAlignment.RIGHT);
        DataFormat format = workbook.createDataFormat();
        decimalStyle.setDataFormat(format.getFormat("#,##0.00"));

        for (int i = 0; i < rowCount; i++) {
            Row row = sheet.getRow(startRowIndex + i);
            if (row != null) {
                Cell cell = row.getCell(columnIndex);
                if (cell != null) {
                    cell.setCellStyle(decimalStyle);
                }
            }
        }
    }

    private static void writeObligationSummaryRow(
            Workbook workbook,
            Sheet sheet,
            int rowIndex,
            long totalCount,
            long totalAmountDue,
            long totalAmountPaid,
            long totalAmountRemaining,
            long overdueCount
    ) {
        CellStyle textStyle = createBoldBorderedStyle(workbook);
        CellStyle numberStyle = createBoldNumberStyle(workbook);

        Row row = sheet.createRow(rowIndex);
        for (int i = 0; i < OBLIGATION_HEADERS.size(); i++) {
            Cell cell = row.createCell(i);
            cell.setCellValue("");
            cell.setCellStyle(textStyle);
        }
        row.getCell(1).setCellValue("Tổng cộng");
        row.getCell(2).setCellValue(totalCount + " công nợ");

        Cell dueCell = row.getCell(6);
        dueCell.setCellValue(totalAmountDue);
        dueCell.setCellStyle(numberStyle);

        Cell paidCell = row.getCell(7);
        paidCell.setCellValue(totalAmountPaid);
        paidCell.setCellStyle(numberStyle);

        Cell remainingCell = row.getCell(8);
        remainingCell.setCellValue(totalAmountRemaining);
        remainingCell.setCellStyle(numberStyle);

        row.getCell(11).setCellValue(overdueCount + " quá hạn");
    }

    private static void writePaymentSummaryRow(
            Workbook workbook,
            Sheet sheet,
            int rowIndex,
            long paymentCount,
            long paidApartmentCount,
            long totalApartments,
            long totalAmount
    ) {
        CellStyle textStyle = createBoldBorderedStyle(workbook);
        CellStyle numberStyle = createBoldNumberStyle(workbook);

        Row row = sheet.createRow(rowIndex);
        for (int i = 0; i < PAYMENT_HEADERS.size(); i++) {
            Cell cell = row.createCell(i);
            cell.setCellValue("");
            cell.setCellStyle(textStyle);
        }
        row.getCell(1).setCellValue("Tổng cộng");
        row.getCell(2).setCellValue(paymentCount + " khoản nộp");
        row.getCell(3).setCellValue(paidApartmentCount + "/" + totalApartments + " căn hộ");

        Cell amountCell = row.getCell(4);
        amountCell.setCellValue(totalAmount);
        amountCell.setCellStyle(numberStyle);
    }

    private static CellStyle createBorderedStyle(Workbook workbook) {
        CellStyle style = workbook.createCellStyle();
        style.setBorderBottom(BorderStyle.THIN);
        style.setBorderLeft(BorderStyle.THIN);
        style.setBorderRight(BorderStyle.THIN);
        style.setBorderTop(BorderStyle.THIN);
        return style;
    }

    private static CellStyle createBoldBorderedStyle(Workbook workbook) {
        CellStyle style = createBorderedStyle(workbook);
        Font boldFont = workbook.createFont();
        boldFont.setBold(true);
        style.setFont(boldFont);
        return style;
    }

    private static CellStyle createBoldNumberStyle(Workbook workbook) {
        CellStyle style = createBoldBorderedStyle(workbook);
        style.setAlignment(HorizontalAlignment.RIGHT);
        DataFormat format = workbook.createDataFormat();
        style.setDataFormat(format.getFormat("#,##0"));
        return style;
    }

    private static String formatObligationStatus(ObligationFilterStatus status) {
        return switch (status) {
            case UNPAID -> "Chưa nộp";
            case PARTIAL -> "Nộp một phần";
            case PAID -> "Đã nộp đủ";
        };
    }

    private static String formatPaymentMethod(String method) {
        if ("CASH".equals(method)) {
            return "Tiền mặt";
        }
        if ("TRANSFER".equals(method)) {
            return "Chuyển khoản";
        }
        return nullToEmpty(method);
    }

    private static String nullToEmpty(String value) {
        return value != null ? value : "";
    }

    private static byte[] writeToBytes(Workbook workbook) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        workbook.write(out);
        return out.toByteArray();
    }
}
