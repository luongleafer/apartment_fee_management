package com.bluemoon.reporting.controller;

import com.bluemoon.common.exception.RequestValidationException;
import com.bluemoon.common.export.ExcelExportUtil;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.time.Clock;

/**
 * Shared HTTP response and {@code format} validation helpers for reporting Excel exports.
 */
final class ReportExportResponses {

    static final String XLSX_MEDIA_TYPE_VALUE =
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    private static final MediaType XLSX_MEDIA_TYPE = MediaType.parseMediaType(XLSX_MEDIA_TYPE_VALUE);

    private ReportExportResponses() {
    }

    static void requireXlsx(String format) {
        if (format == null) {
            return;
        }
        String trimmed = format.trim();
        if (trimmed.isEmpty() || "xlsx".equalsIgnoreCase(trimmed)) {
            return;
        }
        throw new RequestValidationException("format", "Chỉ hỗ trợ định dạng xlsx");
    }

    static ResponseEntity<byte[]> xlsx(byte[] body, String baseName, Clock clock) {
        String filename = ExcelExportUtil.generateExcelFilename(baseName, clock);
        ContentDisposition contentDisposition = ContentDisposition.attachment()
                .filename(filename)
                .build();
        return ResponseEntity.ok()
                .contentType(XLSX_MEDIA_TYPE)
                .header(HttpHeaders.CONTENT_DISPOSITION, contentDisposition.toString())
                .body(body);
    }
}
