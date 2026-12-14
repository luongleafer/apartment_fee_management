package com.bluemoon.residence.service;

import com.bluemoon.common.export.ExcelExportUtil;
import com.bluemoon.residence.entity.Apartment;
import com.bluemoon.residence.entity.ApartmentOwner;
import com.bluemoon.residence.entity.ApartmentStatus;
import com.bluemoon.residence.entity.ApartmentType;
import com.bluemoon.residence.entity.Household;
import com.bluemoon.residence.entity.RelationToHead;
import com.bluemoon.residence.entity.Resident;
import com.bluemoon.residence.entity.ResidentStatus;
import com.bluemoon.residence.repository.ApartmentOwnerRepository;
import com.bluemoon.residence.repository.ApartmentRepository;
import com.bluemoon.residence.repository.HouseholdMemberCount;
import com.bluemoon.residence.repository.HouseholdRepository;
import com.bluemoon.residence.repository.ResidentRepository;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.DataFormat;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Generates Excel ({@code .xlsx}) exports for residence lists using batch lookups to avoid N+1 queries.
 */
@Service
public class ResidenceExportService {

    private static final String APARTMENT_SHEET_NAME = "Căn hộ";
    private static final String APARTMENT_REPORT_TITLE = "DANH SÁCH CĂN HỘ";
    private static final int HEADER_ROW_INDEX = 2;
    private static final int DATA_START_ROW_INDEX = 3;
    private static final int AREA_COLUMN_INDEX = 3;

    private static final List<String> APARTMENT_HEADERS = List.of(
            "Mã căn",
            "Tầng",
            "Loại",
            "Diện tích (m²)",
            "Trạng thái",
            "Chủ sở hữu đại diện",
            "Chủ hộ",
            "Số nhân khẩu"
    );

    private final ApartmentRepository apartmentRepository;
    private final ApartmentOwnerRepository apartmentOwnerRepository;
    private final HouseholdRepository householdRepository;
    private final ResidentRepository residentRepository;
    private final Clock clock;

    public ResidenceExportService(
            ApartmentRepository apartmentRepository,
            ApartmentOwnerRepository apartmentOwnerRepository,
            HouseholdRepository householdRepository,
            ResidentRepository residentRepository,
            Clock clock
    ) {
        this.apartmentRepository = apartmentRepository;
        this.apartmentOwnerRepository = apartmentOwnerRepository;
        this.householdRepository = householdRepository;
        this.residentRepository = residentRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public byte[] exportApartments(
            String keyword,
            Integer floor,
            ApartmentStatus status,
            ApartmentType type
    ) {
        String pattern = ResidenceQuerySupport.toLikePattern(keyword);
        List<Apartment> apartments = apartmentRepository
                .search(pattern, floor, status, type, Pageable.unpaged(Sort.by("code")))
                .getContent();

        List<List<Object>> rows = buildApartmentRows(apartments);

        try (Workbook workbook = ExcelExportUtil.createWorkbook()) {
            Sheet sheet = ExcelExportUtil.createSheet(workbook, APARTMENT_SHEET_NAME);
            int columnCount = APARTMENT_HEADERS.size();
            ExcelExportUtil.createReportTitleRow(sheet, APARTMENT_REPORT_TITLE, columnCount);
            ExcelExportUtil.createExportInfoRow(sheet, columnCount, clock);
            ExcelExportUtil.createHeaderRow(sheet, APARTMENT_HEADERS, HEADER_ROW_INDEX);
            ExcelExportUtil.createDataRows(sheet, rows, DATA_START_ROW_INDEX);
            applyDecimalFormat(workbook, sheet, rows.size(), AREA_COLUMN_INDEX);
            ExcelExportUtil.autoSizeColumns(sheet, columnCount);
            return writeWorkbook(workbook);
        } catch (IOException ex) {
            throw new UncheckedIOException("Failed to build apartment export workbook", ex);
        }
    }

    private List<List<Object>> buildApartmentRows(List<Apartment> apartments) {
        if (apartments.isEmpty()) {
            return List.of();
        }

        List<Long> apartmentIds = apartments.stream()
                .map(Apartment::getId)
                .toList();

        Map<Long, ApartmentOwner> primaryOwnerByApartmentId = apartmentOwnerRepository
                .findCurrentPrimaryOwnersByApartmentIds(apartmentIds)
                .stream()
                .collect(Collectors.toMap(
                        owner -> owner.getApartment().getId(),
                        Function.identity()
                ));

        List<Household> activeHouseholds = householdRepository
                .findByApartmentIdInAndMoveOutDateIsNull(apartmentIds);
        Map<Long, Household> activeHouseholdByApartmentId = activeHouseholds.stream()
                .collect(Collectors.toMap(
                        household -> household.getApartment().getId(),
                        Function.identity()
                ));

        List<Long> activeHouseholdIds = activeHouseholds.stream()
                .map(Household::getId)
                .toList();

        Map<Long, Resident> headByHouseholdId = activeHouseholdIds.isEmpty()
                ? Map.of()
                : residentRepository
                        .findByHouseholdIdInAndRelationToHeadAndStatus(
                                activeHouseholdIds,
                                RelationToHead.HEAD,
                                ResidentStatus.ACTIVE
                        )
                        .stream()
                        .collect(Collectors.toMap(
                                resident -> resident.getHousehold().getId(),
                                Function.identity()
                        ));

        Map<Long, Long> activeCountByHouseholdId = activeHouseholdIds.isEmpty()
                ? Map.of()
                : residentRepository
                        .countByHouseholdIds(activeHouseholdIds, ResidentStatus.ACTIVE)
                        .stream()
                        .collect(Collectors.toMap(
                                HouseholdMemberCount::householdId,
                                HouseholdMemberCount::count
                        ));

        List<List<Object>> rows = new ArrayList<>(apartments.size());
        for (Apartment apartment : apartments) {
            ApartmentOwner primaryOwner = primaryOwnerByApartmentId.get(apartment.getId());
            Household activeHousehold = activeHouseholdByApartmentId.get(apartment.getId());
            Resident head = activeHousehold != null ? headByHouseholdId.get(activeHousehold.getId()) : null;
            long memberCount = activeHousehold != null
                    ? activeCountByHouseholdId.getOrDefault(activeHousehold.getId(), 0L)
                    : 0L;

            rows.add(List.of(
                    apartment.getCode(),
                    apartment.getFloor(),
                    ResidenceLabels.of(apartment.getType()),
                    apartment.getAreaM2(),
                    ResidenceLabels.of(apartment.getStatus()),
                    primaryOwner != null ? primaryOwner.getFullName() : "",
                    head != null ? head.getFullName() : "",
                    memberCount
            ));
        }
        return rows;
    }

    private void applyDecimalFormat(Workbook workbook, Sheet sheet, int rowCount, int columnIndex) {
        if (rowCount == 0) {
            return;
        }
        Row firstDataRow = sheet.getRow(DATA_START_ROW_INDEX);
        if (firstDataRow == null || firstDataRow.getCell(columnIndex) == null) {
            return;
        }
        CellStyle decimalStyle = workbook.createCellStyle();
        decimalStyle.cloneStyleFrom(firstDataRow.getCell(columnIndex).getCellStyle());
        DataFormat dataFormat = workbook.createDataFormat();
        decimalStyle.setDataFormat(dataFormat.getFormat("#,##0.00"));

        for (int i = 0; i < rowCount; i++) {
            Row row = sheet.getRow(DATA_START_ROW_INDEX + i);
            if (row != null) {
                Cell cell = row.getCell(columnIndex);
                if (cell != null) {
                    cell.setCellStyle(decimalStyle);
                }
            }
        }
    }

    private byte[] writeWorkbook(Workbook workbook) throws IOException {
        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            workbook.write(output);
            return output.toByteArray();
        }
    }
}
