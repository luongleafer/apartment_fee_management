package com.bluemoon.support;

import com.bluemoon.residence.entity.Gender;
import com.bluemoon.residence.entity.RelationToHead;
import com.bluemoon.residence.entity.ResidenceChangeType;
import com.bluemoon.residence.entity.ResidenceType;
import com.bluemoon.residence.entity.ResidentStatus;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.Objects;

/**
 * Cleans residence tables and inserts low-level JDBC fixtures for non-transactional integration tests.
 */
@Component
@Profile("test")
public class ResidenceTestData {

    private final JdbcTemplate jdbcTemplate;
    private final Clock clock;

    public ResidenceTestData(JdbcTemplate jdbcTemplate, Clock clock) {
        this.jdbcTemplate = jdbcTemplate;
        this.clock = clock;
    }

    @Transactional
    public void clean() {
        jdbcTemplate.update("DELETE FROM temp_absence");
        jdbcTemplate.update("DELETE FROM temp_residence");
        jdbcTemplate.update("DELETE FROM residence_change");
        jdbcTemplate.update("DELETE FROM apartment_owner");
        jdbcTemplate.update("DELETE FROM resident");
        jdbcTemplate.update("DELETE FROM household");
        jdbcTemplate.update("DELETE FROM apartment");
    }

    @Transactional
    public long apartment(String code) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    """
                            INSERT INTO apartment (code, floor, area_m2, type, status)
                            VALUES (?, ?, ?, ?, ?)
                            """,
                    new String[]{"id"}
            );
            ps.setString(1, code);
            ps.setInt(2, 1);
            ps.setBigDecimal(3, new BigDecimal("75.00"));
            ps.setString(4, "STANDARD");
            ps.setString(5, "VACANT");
            return ps;
        }, keyHolder);
        return extractId(keyHolder, "apartment");
    }

    @Transactional
    public long household(long apartmentId, LocalDate moveIn, LocalDate moveOut) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    """
                            INSERT INTO household (apartment_id, move_in_date, move_out_date)
                            VALUES (?, ?, ?)
                            """,
                    new String[]{"id"}
            );
            ps.setLong(1, apartmentId);
            ps.setDate(2, Date.valueOf(moveIn));
            if (moveOut != null) {
                ps.setDate(3, Date.valueOf(moveOut));
            } else {
                ps.setNull(3, Types.DATE);
            }
            return ps;
        }, keyHolder);
        return extractId(keyHolder, "household");
    }

    @Transactional
    public long resident(
            long householdId,
            String fullName,
            LocalDate dob,
            Gender gender,
            String idNumber,
            RelationToHead rel,
            ResidenceType type,
            ResidentStatus status
    ) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    """
                            INSERT INTO resident (
                                household_id, full_name, date_of_birth, gender, id_number,
                                relation_to_head, residence_type, status
                            )
                            VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                            """,
                    new String[]{"id"}
            );
            ps.setLong(1, householdId);
            ps.setString(2, fullName);
            ps.setDate(3, Date.valueOf(dob));
            ps.setString(4, gender.name());
            if (idNumber != null) {
                ps.setString(5, idNumber);
            } else {
                ps.setNull(5, Types.VARCHAR);
            }
            ps.setString(6, rel.name());
            ps.setString(7, type.name());
            ps.setString(8, status.name());
            return ps;
        }, keyHolder);
        return extractId(keyHolder, "resident");
    }

    @Transactional
    public long change(
            long residentId,
            ResidenceChangeType type,
            long householdId,
            Long fromHouseholdId,
            Long previousHeadId,
            RelationToHead rel,
            LocalDate date,
            long recordedBy
    ) {
        LocalDateTime createdAt = LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    """
                            INSERT INTO residence_change (
                                resident_id, type, household_id, from_household_id, previous_head_id,
                                relation_to_head, change_date, note, recorded_by, created_at
                            )
                            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                            """,
                    new String[]{"id"}
            );
            ps.setLong(1, residentId);
            ps.setString(2, type.name());
            ps.setLong(3, householdId);
            if (fromHouseholdId != null) {
                ps.setLong(4, fromHouseholdId);
            } else {
                ps.setNull(4, Types.BIGINT);
            }
            if (previousHeadId != null) {
                ps.setLong(5, previousHeadId);
            } else {
                ps.setNull(5, Types.BIGINT);
            }
            if (rel != null) {
                ps.setString(6, rel.name());
            } else {
                ps.setNull(6, Types.VARCHAR);
            }
            ps.setDate(7, Date.valueOf(date));
            ps.setNull(8, Types.VARCHAR);
            ps.setLong(9, recordedBy);
            ps.setTimestamp(10, Timestamp.valueOf(createdAt));
            return ps;
        }, keyHolder);
        return extractId(keyHolder, "residence_change");
    }

    @Transactional
    public long tempResidence(long residentId, LocalDate from, LocalDate to) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    """
                            INSERT INTO temp_residence (resident_id, from_date, to_date, reason)
                            VALUES (?, ?, ?, ?)
                            """,
                    new String[]{"id"}
            );
            ps.setLong(1, residentId);
            ps.setDate(2, Date.valueOf(from));
            ps.setDate(3, Date.valueOf(to));
            ps.setNull(4, Types.VARCHAR);
            return ps;
        }, keyHolder);
        return extractId(keyHolder, "temp_residence");
    }

    @Transactional
    public long tempAbsence(long residentId, LocalDate from, LocalDate to) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    """
                            INSERT INTO temp_absence (resident_id, from_date, to_date, destination, reason)
                            VALUES (?, ?, ?, ?, ?)
                            """,
                    new String[]{"id"}
            );
            ps.setLong(1, residentId);
            ps.setDate(2, Date.valueOf(from));
            ps.setDate(3, Date.valueOf(to));
            ps.setNull(4, Types.VARCHAR);
            ps.setNull(5, Types.VARCHAR);
            return ps;
        }, keyHolder);
        return extractId(keyHolder, "temp_absence");
    }

    private long extractId(KeyHolder keyHolder, String tableName) {
        Map<String, Object> keys = keyHolder.getKeys();
        if (keys != null) {
            for (Map.Entry<String, Object> entry : keys.entrySet()) {
                if ("id".equalsIgnoreCase(entry.getKey()) && entry.getValue() instanceof Number number) {
                    return number.longValue();
                }
            }
        }
        return Objects.requireNonNull(keyHolder.getKey(), tableName + " id").longValue();
    }
}
