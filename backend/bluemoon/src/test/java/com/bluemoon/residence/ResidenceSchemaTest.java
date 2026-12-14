package com.bluemoon.residence;

import com.bluemoon.identity.entity.AccountStatus;
import com.bluemoon.identity.entity.Role;
import com.bluemoon.identity.entity.UserAccount;
import com.bluemoon.support.TestUsers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ResidenceSchemaTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private TestUsers testUsers;

    @Test
    void oneActiveHouseholdPerApartment() {
        long apartmentId = insertApartment("601", 6, new BigDecimal("75.50"));

        insertHousehold(apartmentId, LocalDate.of(2023, 1, 1), LocalDate.of(2023, 12, 31));
        insertHousehold(apartmentId, LocalDate.of(2024, 1, 1), LocalDate.of(2024, 12, 31));
        insertHousehold(apartmentId, LocalDate.of(2025, 1, 1), null);

        assertThrows(DataIntegrityViolationException.class, () ->
                insertHousehold(apartmentId, LocalDate.of(2025, 6, 1), null)
        );
    }

    @Test
    void onePrimaryCurrentOwnerPerApartment() {
        long apartmentId = insertApartment("602", 6, new BigDecimal("80.00"));

        insertOwner(apartmentId, "Old Primary", true, LocalDate.of(2020, 1, 1), LocalDate.of(2023, 12, 31));
        insertOwner(apartmentId, "Current Primary", true, LocalDate.of(2024, 1, 1), null);
        insertOwner(apartmentId, "Current Co-Owner", false, LocalDate.of(2024, 1, 1), null);

        assertThrows(DataIntegrityViolationException.class, () ->
                insertOwner(apartmentId, "Second Current Primary", true, LocalDate.of(2024, 6, 1), null)
        );
    }

    @Test
    void oneActiveHeadPerHousehold() {
        long apartmentId = insertApartment("603", 6, new BigDecimal("85.00"));
        long householdId = insertHousehold(apartmentId, LocalDate.of(2024, 1, 1), null);

        insertResident(householdId, "Deceased Head", "HEAD", "DECEASED");
        insertResident(householdId, "Active Head", "HEAD", "ACTIVE");
        insertResident(householdId, "Active Spouse", "SPOUSE", "ACTIVE");

        assertThrows(DataIntegrityViolationException.class, () ->
                insertResident(householdId, "Second Active Head", "HEAD", "ACTIVE")
        );
    }

    @Test
    void residenceChangeColumnsFollowType() {
        UserAccount recorder = testUsers.create("residence_schema_staff", Role.STAFF, AccountStatus.ACTIVE, false);
        long recorderId = recorder.getId();

        long apartment1 = insertApartment("701", 7, new BigDecimal("70.00"));
        long apartment2 = insertApartment("702", 7, new BigDecimal("70.00"));
        long household1 = insertHousehold(apartment1, LocalDate.of(2024, 1, 1), null);
        long household2 = insertHousehold(apartment2, LocalDate.of(2024, 1, 1), null);
        long head = insertResident(household1, "Head One", "HEAD", "ACTIVE");
        long member = insertResident(household1, "Member One", "CHILD", "ACTIVE");

        assertThrows(DataIntegrityViolationException.class, () ->
                insertResidenceChange(member, "FOO", household1, null, null, "CHILD", recorderId)
        );
        assertThrows(DataIntegrityViolationException.class, () ->
                insertResidenceChange(member, "TRANSFER", household2, null, null, "CHILD", recorderId)
        );
        assertThrows(DataIntegrityViolationException.class, () ->
                insertResidenceChange(member, "HEAD_CHANGE", household1, null, null, null, recorderId)
        );
        assertThrows(DataIntegrityViolationException.class, () ->
                insertResidenceChange(member, "BIRTH", household1, null, null, null, recorderId)
        );
        assertThrows(DataIntegrityViolationException.class, () ->
                insertResidenceChange(member, "DEATH", household1, null, null, "CHILD", recorderId)
        );
        assertThrows(DataIntegrityViolationException.class, () ->
                insertResidenceChange(member, "BIRTH", household1, household2, null, "CHILD", recorderId)
        );
        assertThrows(DataIntegrityViolationException.class, () ->
                insertResidenceChange(member, "TRANSFER", household2, household1, head, "CHILD_IN_LAW", recorderId)
        );
        assertThrows(DataIntegrityViolationException.class, () ->
                insertResidenceChange(member, "MOVE_OUT", household1, null, null, "CHILD", recorderId)
        );

        insertResidenceChange(member, "BIRTH", household1, null, null, "CHILD", recorderId);
        insertResidenceChange(member, "DEATH", household1, null, null, null, recorderId);
        insertResidenceChange(head, "MOVE_IN", household1, null, null, "HEAD", recorderId);
        insertResidenceChange(member, "MOVE_OUT", household1, null, null, null, recorderId);
        insertResidenceChange(member, "TRANSFER", household2, household1, null, "CHILD_IN_LAW", recorderId);
        insertResidenceChange(member, "HEAD_CHANGE", household1, null, head, null, recorderId);
    }

    @Test
    void dateRangesAreChecked() {
        assertThrows(DataIntegrityViolationException.class, () ->
                insertApartment("801", 8, BigDecimal.ZERO)
        );

        long apartmentId = insertApartment("802", 8, new BigDecimal("65.00"));
        assertThrows(DataIntegrityViolationException.class, () ->
                insertHousehold(apartmentId, LocalDate.of(2025, 5, 10), LocalDate.of(2025, 5, 9))
        );

        assertThrows(DataIntegrityViolationException.class, () ->
                insertOwner(apartmentId, "Invalid Dates", true, LocalDate.of(2025, 5, 10), LocalDate.of(2025, 5, 9))
        );

        long householdId = insertHousehold(apartmentId, LocalDate.of(2025, 1, 1), null);
        long residentId = insertResident(householdId, "Resident One", "HEAD", "ACTIVE");

        assertThrows(DataIntegrityViolationException.class, () ->
                jdbcTemplate.update(
                        "INSERT INTO temp_absence (resident_id, from_date, to_date, destination, reason) VALUES (?, ?, ?, ?, ?)",
                        residentId,
                        Date.valueOf(LocalDate.of(2025, 6, 10)),
                        Date.valueOf(LocalDate.of(2025, 6, 9)),
                        "Ha Noi",
                        "Work"
                )
        );

        assertThrows(DataIntegrityViolationException.class, () ->
                jdbcTemplate.update(
                        "INSERT INTO temp_residence (resident_id, from_date, to_date, reason) VALUES (?, ?, ?, ?)",
                        residentId,
                        Date.valueOf(LocalDate.of(2025, 6, 10)),
                        Date.valueOf(LocalDate.of(2025, 6, 9)),
                        "Stay"
                )
        );
    }

    @Test
    void residenceChangeHasCorrectionColumns() {
        Map<String, Map<String, Object>> columns = jdbcTemplate.queryForList(
                "SELECT COLUMN_NAME, DATA_TYPE, IS_NULLABLE FROM INFORMATION_SCHEMA.COLUMNS "
                        + "WHERE TABLE_NAME = 'residence_change'"
        ).stream().collect(Collectors.toMap(
                row -> ((String) row.get("COLUMN_NAME")).toLowerCase(),
                row -> row
        ));

        assertTrue(columns.containsKey("original_change_date"));
        assertEquals("DATE", ((String) columns.get("original_change_date").get("DATA_TYPE")).toUpperCase());
        assertEquals("YES", columns.get("original_change_date").get("IS_NULLABLE"));

        assertTrue(columns.containsKey("corrected_at"));
        assertEquals("YES", columns.get("corrected_at").get("IS_NULLABLE"));

        assertTrue(columns.containsKey("corrected_by"));
        assertEquals("YES", columns.get("corrected_by").get("IS_NULLABLE"));

        UserAccount recorder = testUsers.create("residence_corr_staff", Role.STAFF, AccountStatus.ACTIVE, false);
        long apartmentId = insertApartment("803", 8, new BigDecimal("72.00"));
        long householdId = insertHousehold(apartmentId, LocalDate.of(2025, 1, 1), null);
        long residentId = insertResident(householdId, "Resident Corr", "HEAD", "ACTIVE");

        assertThrows(DataIntegrityViolationException.class, () ->
                jdbcTemplate.update(
                        "INSERT INTO residence_change "
                                + "(resident_id, type, household_id, relation_to_head, change_date, recorded_by, created_at, "
                                + "original_change_date, corrected_at, corrected_by) "
                                + "VALUES (?, 'MOVE_IN', ?, 'HEAD', ?, ?, ?, ?, ?, ?)",
                        residentId,
                        householdId,
                        Date.valueOf(LocalDate.of(2025, 1, 2)),
                        recorder.getId(),
                        Timestamp.valueOf(LocalDateTime.of(2025, 1, 2, 10, 0, 0)),
                        Date.valueOf(LocalDate.of(2025, 1, 1)),
                        Timestamp.valueOf(LocalDateTime.of(2025, 1, 3, 10, 0, 0)),
                        999_999_999L
                )
        );
    }

    private long insertApartment(String code, int floor, BigDecimal areaM2) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO apartment (code, floor, area_m2, type, status) VALUES (?, ?, ?, 'STANDARD', 'VACANT')",
                    new String[]{"id"}
            );
            ps.setString(1, code);
            ps.setInt(2, floor);
            ps.setBigDecimal(3, areaM2);
            return ps;
        }, keyHolder);
        return Objects.requireNonNull(keyHolder.getKey()).longValue();
    }

    private long insertHousehold(long apartmentId, LocalDate moveInDate, LocalDate moveOutDate) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO household (apartment_id, move_in_date, move_out_date) VALUES (?, ?, ?)",
                    new String[]{"id"}
            );
            ps.setLong(1, apartmentId);
            ps.setDate(2, Date.valueOf(moveInDate));
            ps.setObject(3, moveOutDate == null ? null : Date.valueOf(moveOutDate));
            return ps;
        }, keyHolder);
        return Objects.requireNonNull(keyHolder.getKey()).longValue();
    }

    private void insertOwner(
            long apartmentId,
            String fullName,
            boolean isPrimary,
            LocalDate fromDate,
            LocalDate toDate
    ) {
        jdbcTemplate.update(
                "INSERT INTO apartment_owner (apartment_id, full_name, is_primary, from_date, to_date) VALUES (?, ?, ?, ?, ?)",
                apartmentId,
                fullName,
                isPrimary,
                Date.valueOf(fromDate),
                toDate == null ? null : Date.valueOf(toDate)
        );
    }

    private long insertResident(long householdId, String fullName, String relationToHead, String status) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO resident (household_id, full_name, date_of_birth, gender, relation_to_head, residence_type, status) "
                            + "VALUES (?, ?, ?, 'MALE', ?, 'PERMANENT', ?)",
                    new String[]{"id"}
            );
            ps.setLong(1, householdId);
            ps.setString(2, fullName);
            ps.setDate(3, Date.valueOf(LocalDate.of(1990, 1, 1)));
            ps.setString(4, relationToHead);
            ps.setString(5, status);
            return ps;
        }, keyHolder);
        return Objects.requireNonNull(keyHolder.getKey()).longValue();
    }

    private void insertResidenceChange(
            long residentId,
            String type,
            long householdId,
            Long fromHouseholdId,
            Long previousHeadId,
            String relationToHead,
            long recordedBy
    ) {
        jdbcTemplate.update(
                "INSERT INTO residence_change "
                        + "(resident_id, type, household_id, from_household_id, previous_head_id, relation_to_head, change_date, recorded_by, created_at) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                residentId,
                type,
                householdId,
                fromHouseholdId,
                previousHeadId,
                relationToHead,
                Date.valueOf(LocalDate.of(2025, 1, 1)),
                recordedBy,
                Timestamp.valueOf(LocalDateTime.of(2025, 1, 1, 10, 0, 0))
        );
    }
}
