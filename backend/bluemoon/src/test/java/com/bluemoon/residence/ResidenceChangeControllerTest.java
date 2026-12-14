package com.bluemoon.residence;

import com.bluemoon.identity.entity.AccountStatus;
import com.bluemoon.identity.entity.Role;
import com.bluemoon.identity.entity.UserAccount;
import com.bluemoon.identity.repository.UserAccountRepository;
import com.bluemoon.residence.entity.Gender;
import com.bluemoon.residence.entity.RelationToHead;
import com.bluemoon.residence.entity.ResidenceChangeType;
import com.bluemoon.residence.entity.ResidenceType;
import com.bluemoon.residence.entity.ResidentStatus;
import com.bluemoon.support.ResidenceTestData;
import com.bluemoon.support.TestUsers;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.sql.Date;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ResidenceChangeControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private ResidenceTestData residenceTestData;

    @Autowired
    private TestUsers testUsers;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private Clock clock;

    private UserAccount staff;
    private String staffToken;
    private String accountantToken;

    @BeforeEach
    void setUp() {
        residenceTestData.clean();
        userAccountRepository.deleteAll();
        staff = testUsers.create("staff_chg", Role.STAFF, AccountStatus.ACTIVE, false);
        UserAccount accountant = testUsers.create("acc_chg", Role.ACCOUNTANT, AccountStatus.ACTIVE, false);
        staffToken = testUsers.tokenFor(staff);
        accountantToken = testUsers.tokenFor(accountant);
    }

    @AfterEach
    void tearDown() {
        residenceTestData.clean();
    }

    private record HouseholdFixture(long apartmentId, long householdId, long headId) {
    }

    private HouseholdFixture createOccupiedHousehold(String aptCode, LocalDate moveInDate, boolean logHeadMoveIn) {
        long aptId = residenceTestData.apartment(aptCode);
        jdbcTemplate.update("UPDATE apartment SET status = 'OCCUPIED' WHERE id = ?", aptId);
        long householdId = residenceTestData.household(aptId, moveInDate, null);
        long headId = residenceTestData.resident(
                householdId,
                "Chủ Hộ " + aptCode,
                LocalDate.of(1980, 1, 1),
                Gender.MALE,
                null,
                RelationToHead.HEAD,
                ResidenceType.PERMANENT,
                ResidentStatus.ACTIVE
        );
        if (logHeadMoveIn) {
            residenceTestData.change(
                    headId,
                    ResidenceChangeType.MOVE_IN,
                    householdId,
                    null,
                    null,
                    RelationToHead.HEAD,
                    moveInDate,
                    staff.getId()
            );
        }
        return new HouseholdFixture(aptId, householdId, headId);
    }

    private long addActiveMember(
            long householdId,
            String name,
            RelationToHead relation,
            ResidenceType residenceType,
            LocalDate moveInDate
    ) {
        long memberId = residenceTestData.resident(
                householdId,
                name,
                LocalDate.of(1995, 5, 5),
                Gender.FEMALE,
                null,
                relation,
                residenceType,
                ResidentStatus.ACTIVE
        );
        residenceTestData.change(
                memberId,
                ResidenceChangeType.MOVE_IN,
                householdId,
                null,
                null,
                relation,
                moveInDate,
                staff.getId()
        );
        return memberId;
    }

    private int changeCount() {
        Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM residence_change", Integer.class);
        return count != null ? count : 0;
    }

    @Test
    void deathOfMemberSetsDeceasedAndLogs() throws Exception {
        HouseholdFixture hh = createOccupiedHousehold("701", LocalDate.of(2026, 1, 1), true);
        long memberId = addActiveMember(
                hh.householdId(), "Nguyễn Thị Con", RelationToHead.CHILD,
                ResidenceType.PERMANENT, LocalDate.of(2026, 1, 1)
        );

        String body = """
                {
                  "type": "DEATH",
                  "changeDate": "2026-12-10",
                  "note": "  Khai tử tại phường  "
                }
                """;

        mockMvc.perform(post("/api/residents/{id}/changes", memberId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(notNullValue()))
                .andExpect(jsonPath("$[0].type").value("DEATH"))
                .andExpect(jsonPath("$[0].residentId").value(memberId))
                .andExpect(jsonPath("$[0].householdId").value(hh.householdId()))
                .andExpect(jsonPath("$[0].fromHouseholdId").value(nullValue()))
                .andExpect(jsonPath("$[0].previousHeadId").value(nullValue()))
                .andExpect(jsonPath("$[0].relationToHead").value(nullValue()))
                .andExpect(jsonPath("$[0].changeDate").value("2026-12-10"))
                .andExpect(jsonPath("$[0].note").value("Khai tử tại phường"))
                .andExpect(jsonPath("$[0].recordedBy.id").value(staff.getId()))
                .andExpect(jsonPath("$[0].recordedBy.fullName").value(staff.getFullName()))
                .andExpect(jsonPath("$[0].createdAt").value(notNullValue()))
                .andExpect(jsonPath("$[0].originalChangeDate").value(nullValue()))
                .andExpect(jsonPath("$[0].correctedAt").value(nullValue()))
                .andExpect(jsonPath("$[0].correctedBy").value(nullValue()));

        Map<String, Object> residentRow = jdbcTemplate.queryForMap(
                "SELECT household_id, status, relation_to_head FROM resident WHERE id = ?",
                memberId
        );
        assertEquals(hh.householdId(), ((Number) residentRow.get("household_id")).longValue());
        assertEquals("DECEASED", residentRow.get("status"));
        assertEquals("CHILD", residentRow.get("relation_to_head"));

        assertNull(jdbcTemplate.queryForObject(
                "SELECT move_out_date FROM household WHERE id = ?", Date.class, hh.householdId()
        ));
        assertEquals("OCCUPIED", jdbcTemplate.queryForObject(
                "SELECT status FROM apartment WHERE id = ?", String.class, hh.apartmentId()
        ));

        Map<String, Object> changeRow = jdbcTemplate.queryForMap(
                """
                        SELECT type, household_id, from_household_id, previous_head_id,
                               relation_to_head, change_date, note, recorded_by, created_at
                        FROM residence_change
                        WHERE resident_id = ? AND type = 'DEATH'
                        """,
                memberId
        );
        assertEquals("DEATH", changeRow.get("type"));
        assertEquals(hh.householdId(), ((Number) changeRow.get("household_id")).longValue());
        assertNull(changeRow.get("from_household_id"));
        assertNull(changeRow.get("previous_head_id"));
        assertNull(changeRow.get("relation_to_head"));
        assertEquals(Date.valueOf(LocalDate.of(2026, 12, 10)), changeRow.get("change_date"));
        assertEquals("Khai tử tại phường", changeRow.get("note"));
        assertEquals(staff.getId(), ((Number) changeRow.get("recorded_by")).longValue());
        assertNotNull(changeRow.get("created_at"));
    }

    @Test
    void moveOutOfMember() throws Exception {
        HouseholdFixture hh = createOccupiedHousehold("702", LocalDate.of(2026, 1, 1), true);
        long memberId = addActiveMember(
                hh.householdId(), "Lê Văn Em", RelationToHead.SIBLING,
                ResidenceType.TEMPORARY, LocalDate.of(2026, 2, 1)
        );

        String body = """
                {
                  "type": "MOVE_OUT",
                  "changeDate": "2026-12-10",
                  "note": "Chuyển đi Đà Nẵng"
                }
                """;

        mockMvc.perform(post("/api/residents/{id}/changes", memberId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].type").value("MOVE_OUT"))
                .andExpect(jsonPath("$[0].residentId").value(memberId))
                .andExpect(jsonPath("$[0].householdId").value(hh.householdId()))
                .andExpect(jsonPath("$[0].fromHouseholdId").value(nullValue()))
                .andExpect(jsonPath("$[0].relationToHead").value(nullValue()))
                .andExpect(jsonPath("$[0].changeDate").value("2026-12-10"))
                .andExpect(jsonPath("$[0].note").value("Chuyển đi Đà Nẵng"))
                .andExpect(jsonPath("$[0].recordedBy.id").value(staff.getId()));

        Map<String, Object> residentRow = jdbcTemplate.queryForMap(
                "SELECT household_id, status, residence_type FROM resident WHERE id = ?",
                memberId
        );
        assertEquals(hh.householdId(), ((Number) residentRow.get("household_id")).longValue());
        assertEquals("MOVED_OUT", residentRow.get("status"));
        assertEquals("TEMPORARY", residentRow.get("residence_type"));

        assertNull(jdbcTemplate.queryForObject(
                "SELECT move_out_date FROM household WHERE id = ?", Date.class, hh.householdId()
        ));
        assertEquals("OCCUPIED", jdbcTemplate.queryForObject(
                "SELECT status FROM apartment WHERE id = ?", String.class, hh.apartmentId()
        ));

        Map<String, Object> changeRow = jdbcTemplate.queryForMap(
                """
                        SELECT household_id, from_household_id, previous_head_id, relation_to_head,
                               change_date, note, recorded_by
                        FROM residence_change
                        WHERE resident_id = ? AND type = 'MOVE_OUT'
                        """,
                memberId
        );
        assertEquals(hh.householdId(), ((Number) changeRow.get("household_id")).longValue());
        assertNull(changeRow.get("from_household_id"));
        assertNull(changeRow.get("previous_head_id"));
        assertNull(changeRow.get("relation_to_head"));
        assertEquals(Date.valueOf(LocalDate.of(2026, 12, 10)), changeRow.get("change_date"));
        assertEquals("Chuyển đi Đà Nẵng", changeRow.get("note"));
        assertEquals(staff.getId(), ((Number) changeRow.get("recorded_by")).longValue());
    }

    @Test
    void transferMemberToOtherHousehold() throws Exception {
        HouseholdFixture source = createOccupiedHousehold("703", LocalDate.of(2026, 1, 1), true);
        HouseholdFixture target = createOccupiedHousehold("704", LocalDate.of(2026, 2, 1), true);
        long memberId = addActiveMember(
                source.householdId(), "Trần Thị Con", RelationToHead.CHILD,
                ResidenceType.TEMPORARY, LocalDate.of(2026, 1, 15)
        );

        String body = """
                {
                  "type": "TRANSFER",
                  "changeDate": "2026-12-10",
                  "note": "Kết hôn chuyển sang căn 704",
                  "toHouseholdId": %d,
                  "relationToHead": "SPOUSE"
                }
                """.formatted(target.householdId());

        mockMvc.perform(post("/api/residents/{id}/changes", memberId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].type").value("TRANSFER"))
                .andExpect(jsonPath("$[0].residentId").value(memberId))
                .andExpect(jsonPath("$[0].householdId").value(target.householdId()))
                .andExpect(jsonPath("$[0].fromHouseholdId").value(source.householdId()))
                .andExpect(jsonPath("$[0].previousHeadId").value(nullValue()))
                .andExpect(jsonPath("$[0].relationToHead").value("SPOUSE"))
                .andExpect(jsonPath("$[0].changeDate").value("2026-12-10"))
                .andExpect(jsonPath("$[0].note").value("Kết hôn chuyển sang căn 704"))
                .andExpect(jsonPath("$[0].recordedBy.id").value(staff.getId()));

        Map<String, Object> residentRow = jdbcTemplate.queryForMap(
                "SELECT household_id, relation_to_head, residence_type, status FROM resident WHERE id = ?",
                memberId
        );
        assertEquals(target.householdId(), ((Number) residentRow.get("household_id")).longValue());
        assertEquals("SPOUSE", residentRow.get("relation_to_head"));
        assertEquals("TEMPORARY", residentRow.get("residence_type"));
        assertEquals("ACTIVE", residentRow.get("status"));

        assertNull(jdbcTemplate.queryForObject(
                "SELECT move_out_date FROM household WHERE id = ?", Date.class, source.householdId()
        ));
        assertEquals("OCCUPIED", jdbcTemplate.queryForObject(
                "SELECT status FROM apartment WHERE id = ?", String.class, source.apartmentId()
        ));

        Map<String, Object> changeRow = jdbcTemplate.queryForMap(
                """
                        SELECT household_id, from_household_id, previous_head_id, relation_to_head,
                               change_date, note, recorded_by
                        FROM residence_change
                        WHERE resident_id = ? AND type = 'TRANSFER'
                        """,
                memberId
        );
        assertEquals(target.householdId(), ((Number) changeRow.get("household_id")).longValue());
        assertEquals(source.householdId(), ((Number) changeRow.get("from_household_id")).longValue());
        assertNull(changeRow.get("previous_head_id"));
        assertEquals("SPOUSE", changeRow.get("relation_to_head"));
        assertEquals(Date.valueOf(LocalDate.of(2026, 12, 10)), changeRow.get("change_date"));
        assertEquals("Kết hôn chuyển sang căn 704", changeRow.get("note"));
        assertEquals(staff.getId(), ((Number) changeRow.get("recorded_by")).longValue());
    }

    @Test
    void lastHeadDeathEndsHouseholdAndVacatesApartment() throws Exception {
        HouseholdFixture hh = createOccupiedHousehold("705", LocalDate.of(2026, 1, 1), true);
        // Inactive member in the same household must not prevent ending the household.
        residenceTestData.resident(
                hh.householdId(), "Cựu Thành Viên", LocalDate.of(1990, 1, 1), Gender.FEMALE,
                null, RelationToHead.CHILD, ResidenceType.PERMANENT, ResidentStatus.MOVED_OUT
        );

        String body = """
                {
                  "type": "DEATH",
                  "changeDate": "2026-12-10",
                  "note": "Chủ hộ mất, kết thúc hộ"
                }
                """;

        mockMvc.perform(post("/api/residents/{id}/changes", hh.headId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].type").value("DEATH"))
                .andExpect(jsonPath("$[0].residentId").value(hh.headId()))
                .andExpect(jsonPath("$[0].householdId").value(hh.householdId()))
                .andExpect(jsonPath("$[0].changeDate").value("2026-12-10"));

        assertEquals("DECEASED", jdbcTemplate.queryForObject(
                "SELECT status FROM resident WHERE id = ?", String.class, hh.headId()
        ));
        assertEquals(Date.valueOf(LocalDate.of(2026, 12, 10)), jdbcTemplate.queryForObject(
                "SELECT move_out_date FROM household WHERE id = ?", Date.class, hh.householdId()
        ));
        assertEquals("VACANT", jdbcTemplate.queryForObject(
                "SELECT status FROM apartment WHERE id = ?", String.class, hh.apartmentId()
        ));

        Map<String, Object> changeRow = jdbcTemplate.queryForMap(
                "SELECT household_id, from_household_id, relation_to_head, change_date FROM residence_change WHERE resident_id = ? AND type = 'DEATH'",
                hh.headId()
        );
        assertEquals(hh.householdId(), ((Number) changeRow.get("household_id")).longValue());
        assertNull(changeRow.get("from_household_id"));
        assertNull(changeRow.get("relation_to_head"));
        assertEquals(Date.valueOf(LocalDate.of(2026, 12, 10)), changeRow.get("change_date"));
    }

    @Test
    void lastHeadTransferBeforeMoveInDateRejected() throws Exception {
        // JDBC fixture without any residence_change row for the head (Review Focus 3)
        HouseholdFixture source = createOccupiedHousehold("706", LocalDate.of(2026, 12, 10), false);
        HouseholdFixture target = createOccupiedHousehold("707", LocalDate.of(2026, 1, 1), true);
        int changesBefore = changeCount();

        String body = """
                {
                  "type": "TRANSFER",
                  "changeDate": "2026-12-09",
                  "toHouseholdId": %d,
                  "relationToHead": "OTHER"
                }
                """.formatted(target.householdId());

        mockMvc.perform(post("/api/residents/{id}/changes", source.headId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_DATE_RANGE"))
                .andExpect(jsonPath("$.message").value("Ngày không hợp lệ so với các biến đổi trước đó"));

        Map<String, Object> headRow = jdbcTemplate.queryForMap(
                "SELECT household_id, relation_to_head, status FROM resident WHERE id = ?",
                source.headId()
        );
        assertEquals(source.householdId(), ((Number) headRow.get("household_id")).longValue());
        assertEquals("HEAD", headRow.get("relation_to_head"));
        assertEquals("ACTIVE", headRow.get("status"));
        assertNull(jdbcTemplate.queryForObject(
                "SELECT move_out_date FROM household WHERE id = ?", Date.class, source.householdId()
        ));
        assertEquals("OCCUPIED", jdbcTemplate.queryForObject(
                "SELECT status FROM apartment WHERE id = ?", String.class, source.apartmentId()
        ));
        assertEquals(changesBefore, changeCount());
    }

    @Test
    void transferToUnknownHouseholdIs404() throws Exception {
        HouseholdFixture source = createOccupiedHousehold("708", LocalDate.of(2026, 1, 1), true);
        long memberId = addActiveMember(
                source.householdId(), "Thành Viên A", RelationToHead.CHILD,
                ResidenceType.PERMANENT, LocalDate.of(2026, 1, 1)
        );
        int changesBefore = changeCount();

        String body = """
                {
                  "type": "TRANSFER",
                  "changeDate": "2026-12-10",
                  "toHouseholdId": 999999,
                  "relationToHead": "OTHER"
                }
                """;

        mockMvc.perform(post("/api/residents/{id}/changes", memberId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Không tìm thấy hộ"));

        assertEquals(source.householdId(), jdbcTemplate.queryForObject(
                "SELECT household_id FROM resident WHERE id = ?", Long.class, memberId
        ));
        assertEquals(changesBefore, changeCount());
    }

    @Test
    void changeBeforeLatestChangeRejected() throws Exception {
        HouseholdFixture hh = createOccupiedHousehold("709", LocalDate.of(2026, 1, 1), true);
        long memberId = addActiveMember(
                hh.householdId(), "Thành Viên B", RelationToHead.CHILD,
                ResidenceType.PERMANENT, LocalDate.of(2026, 6, 10)
        );
        int changesBefore = changeCount();

        String body = """
                {
                  "type": "MOVE_OUT",
                  "changeDate": "2026-06-09"
                }
                """;

        mockMvc.perform(post("/api/residents/{id}/changes", memberId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_DATE_RANGE"))
                .andExpect(jsonPath("$.message").value("Ngày không hợp lệ so với các biến đổi trước đó"));

        assertEquals("ACTIVE", jdbcTemplate.queryForObject(
                "SELECT status FROM resident WHERE id = ?", String.class, memberId
        ));
        assertEquals(changesBefore, changeCount());
    }

    @Test
    void futureChangeDateIs400() throws Exception {
        HouseholdFixture hh = createOccupiedHousehold("710", LocalDate.of(2026, 1, 1), true);
        long memberId = addActiveMember(
                hh.householdId(), "Thành Viên C", RelationToHead.CHILD,
                ResidenceType.PERMANENT, LocalDate.of(2026, 1, 1)
        );
        int changesBefore = changeCount();
        LocalDate futureDate = LocalDate.now(clock).plusDays(2);

        String body = """
                {
                  "type": "MOVE_OUT",
                  "changeDate": "%s"
                }
                """.formatted(futureDate);

        mockMvc.perform(post("/api/residents/{id}/changes", memberId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[0].field").value("changeDate"))
                .andExpect(jsonPath("$.errors[0].message").value("Ngày không được ở tương lai"));

        assertEquals("ACTIVE", jdbcTemplate.queryForObject(
                "SELECT status FROM resident WHERE id = ?", String.class, memberId
        ));
        assertEquals(changesBefore, changeCount());
    }

    @Test
    void birthTypeIs400() throws Exception {
        HouseholdFixture hh = createOccupiedHousehold("711", LocalDate.of(2026, 1, 1), true);
        long memberId = addActiveMember(
                hh.householdId(), "Thành Viên D", RelationToHead.CHILD,
                ResidenceType.PERMANENT, LocalDate.of(2026, 1, 1)
        );
        int changesBefore = changeCount();

        String body = """
                {
                  "type": "BIRTH",
                  "changeDate": "2026-12-10"
                }
                """;

        mockMvc.perform(post("/api/residents/{id}/changes", memberId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors", hasSize(1)))
                .andExpect(jsonPath("$.errors[0].field").value("type"))
                .andExpect(jsonPath("$.errors[0].message").value("Loại biến đổi không hợp lệ"));

        assertEquals("ACTIVE", jdbcTemplate.queryForObject(
                "SELECT status FROM resident WHERE id = ?", String.class, memberId
        ));
        assertEquals(changesBefore, changeCount());
    }

    @Test
    void toHouseholdIdWithDeathIs400() throws Exception {
        HouseholdFixture hh = createOccupiedHousehold("712", LocalDate.of(2026, 1, 1), true);
        HouseholdFixture other = createOccupiedHousehold("713", LocalDate.of(2026, 1, 1), true);
        long memberId = addActiveMember(
                hh.householdId(), "Thành Viên E", RelationToHead.CHILD,
                ResidenceType.PERMANENT, LocalDate.of(2026, 1, 1)
        );
        int changesBefore = changeCount();

        String body = """
                {
                  "type": "DEATH",
                  "changeDate": "2026-12-10",
                  "toHouseholdId": %d
                }
                """.formatted(other.householdId());

        mockMvc.perform(post("/api/residents/{id}/changes", memberId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors", hasSize(1)))
                .andExpect(jsonPath("$.errors[0].field").value("toHouseholdId"))
                .andExpect(jsonPath("$.errors[0].message").value("Trường này không dùng cho trường hợp này"));

        assertEquals("ACTIVE", jdbcTemplate.queryForObject(
                "SELECT status FROM resident WHERE id = ?", String.class, memberId
        ));
        assertEquals(changesBefore, changeCount());
    }

    @Test
    void transferMissingTargetIs400() throws Exception {
        HouseholdFixture hh = createOccupiedHousehold("714", LocalDate.of(2026, 1, 1), true);
        long memberId = addActiveMember(
                hh.householdId(), "Thành Viên F", RelationToHead.CHILD,
                ResidenceType.PERMANENT, LocalDate.of(2026, 1, 1)
        );
        int changesBefore = changeCount();

        String body = """
                {
                  "type": "TRANSFER",
                  "changeDate": "2026-12-10",
                  "toHouseholdId": null,
                  "relationToHead": "OTHER"
                }
                """;

        mockMvc.perform(post("/api/residents/{id}/changes", memberId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors", hasSize(1)))
                .andExpect(jsonPath("$.errors[0].field").value("toHouseholdId"))
                .andExpect(jsonPath("$.errors[0].message").value("Không được để trống"));

        assertEquals(hh.householdId(), jdbcTemplate.queryForObject(
                "SELECT household_id FROM resident WHERE id = ?", Long.class, memberId
        ));
        assertEquals(changesBefore, changeCount());
    }

    @Test
    void transferToSameHouseholdRejected() throws Exception {
        HouseholdFixture hh = createOccupiedHousehold("715", LocalDate.of(2026, 1, 1), true);
        long memberId = addActiveMember(
                hh.householdId(), "Thành Viên G", RelationToHead.CHILD,
                ResidenceType.PERMANENT, LocalDate.of(2026, 1, 1)
        );
        int changesBefore = changeCount();

        String body = """
                {
                  "type": "TRANSFER",
                  "changeDate": "2026-12-10",
                  "toHouseholdId": %d,
                  "relationToHead": "OTHER"
                }
                """.formatted(hh.householdId());

        mockMvc.perform(post("/api/residents/{id}/changes", memberId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("BUSINESS_RULE_VIOLATION"))
                .andExpect(jsonPath("$.message").value("Nhân khẩu đang ở hộ này"));

        assertEquals(hh.householdId(), jdbcTemplate.queryForObject(
                "SELECT household_id FROM resident WHERE id = ?", Long.class, memberId
        ));
        assertEquals("CHILD", jdbcTemplate.queryForObject(
                "SELECT relation_to_head FROM resident WHERE id = ?", String.class, memberId
        ));
        assertEquals(changesBefore, changeCount());
    }

    @Test
    void transferToEndedHouseholdRejected() throws Exception {
        HouseholdFixture source = createOccupiedHousehold("716", LocalDate.of(2026, 1, 1), true);
        long memberId = addActiveMember(
                source.householdId(), "Thành Viên H", RelationToHead.CHILD,
                ResidenceType.PERMANENT, LocalDate.of(2026, 1, 1)
        );
        long endedAptId = residenceTestData.apartment("717");
        long endedHouseholdId = residenceTestData.household(
                endedAptId, LocalDate.of(2025, 1, 1), LocalDate.of(2025, 12, 31)
        );
        int changesBefore = changeCount();

        String body = """
                {
                  "type": "TRANSFER",
                  "changeDate": "2026-12-10",
                  "toHouseholdId": %d,
                  "relationToHead": "OTHER"
                }
                """.formatted(endedHouseholdId);

        mockMvc.perform(post("/api/residents/{id}/changes", memberId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("HOUSEHOLD_ENDED"))
                .andExpect(jsonPath("$.message").value("Hộ đã chuyển đi, không thể thay đổi"));

        assertEquals(source.householdId(), jdbcTemplate.queryForObject(
                "SELECT household_id FROM resident WHERE id = ?", Long.class, memberId
        ));
        assertEquals(changesBefore, changeCount());
    }

    @Test
    void transferAsHeadRejected() throws Exception {
        HouseholdFixture source = createOccupiedHousehold("718", LocalDate.of(2026, 1, 1), true);
        HouseholdFixture target = createOccupiedHousehold("719", LocalDate.of(2026, 1, 1), true);
        long memberId = addActiveMember(
                source.householdId(), "Thành Viên I", RelationToHead.CHILD,
                ResidenceType.PERMANENT, LocalDate.of(2026, 1, 1)
        );
        int changesBefore = changeCount();

        String body = """
                {
                  "type": "TRANSFER",
                  "changeDate": "2026-12-10",
                  "toHouseholdId": %d,
                  "relationToHead": "HEAD"
                }
                """.formatted(target.householdId());

        mockMvc.perform(post("/api/residents/{id}/changes", memberId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_RELATIONS"))
                .andExpect(jsonPath("$.message").value("Đổi chủ hộ phải dùng thao tác đổi chủ hộ"));

        assertEquals(source.householdId(), jdbcTemplate.queryForObject(
                "SELECT household_id FROM resident WHERE id = ?", Long.class, memberId
        ));
        assertEquals("CHILD", jdbcTemplate.queryForObject(
                "SELECT relation_to_head FROM resident WHERE id = ?", String.class, memberId
        ));
        assertEquals(changesBefore, changeCount());
    }

    @Test
    void changeOnDeceasedResidentRejected() throws Exception {
        HouseholdFixture hh = createOccupiedHousehold("720", LocalDate.of(2026, 1, 1), true);
        long deceasedId = residenceTestData.resident(
                hh.householdId(), "Người Đã Mất", LocalDate.of(1950, 1, 1), Gender.MALE,
                null, RelationToHead.PARENT, ResidenceType.PERMANENT, ResidentStatus.DECEASED
        );
        int changesBefore = changeCount();

        String body = """
                {
                  "type": "MOVE_OUT",
                  "changeDate": "2026-12-10"
                }
                """;

        mockMvc.perform(post("/api/residents/{id}/changes", deceasedId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("RESIDENT_INACTIVE"))
                .andExpect(jsonPath("$.message").value("Nhân khẩu không còn ở BlueMoon, không thể thay đổi"));

        assertEquals("DECEASED", jdbcTemplate.queryForObject(
                "SELECT status FROM resident WHERE id = ?", String.class, deceasedId
        ));
        assertEquals(changesBefore, changeCount());
    }

    @Test
    void newHeadForNonHeadIs400() throws Exception {
        HouseholdFixture hh = createOccupiedHousehold("721", LocalDate.of(2026, 1, 1), true);
        long memberId = addActiveMember(
                hh.householdId(), "Thành Viên J", RelationToHead.CHILD,
                ResidenceType.PERMANENT, LocalDate.of(2026, 1, 1)
        );
        int changesBefore = changeCount();

        String body = """
                {
                  "type": "MOVE_OUT",
                  "changeDate": "2026-12-10",
                  "newHead": {
                    "residentId": %d,
                    "relations": []
                  }
                }
                """.formatted(hh.headId());

        mockMvc.perform(post("/api/residents/{id}/changes", memberId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors", hasSize(1)))
                .andExpect(jsonPath("$.errors[0].field").value("newHead"))
                .andExpect(jsonPath("$.errors[0].message").value("Trường này không dùng cho trường hợp này"));

        assertEquals("ACTIVE", jdbcTemplate.queryForObject(
                "SELECT status FROM resident WHERE id = ?", String.class, memberId
        ));
        assertEquals(changesBefore, changeCount());
    }

    @Test
    void newHeadForLastHeadIs400() throws Exception {
        HouseholdFixture hh = createOccupiedHousehold("722", LocalDate.of(2026, 1, 1), true);
        int changesBefore = changeCount();

        String body = """
                {
                  "type": "DEATH",
                  "changeDate": "2026-12-10",
                  "newHead": {
                    "residentId": %d,
                    "relations": []
                  }
                }
                """.formatted(hh.headId());

        mockMvc.perform(post("/api/residents/{id}/changes", hh.headId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors", hasSize(1)))
                .andExpect(jsonPath("$.errors[0].field").value("newHead"))
                .andExpect(jsonPath("$.errors[0].message").value("Trường này không dùng cho trường hợp này"));

        assertEquals("ACTIVE", jdbcTemplate.queryForObject(
                "SELECT status FROM resident WHERE id = ?", String.class, hh.headId()
        ));
        assertNull(jdbcTemplate.queryForObject(
                "SELECT move_out_date FROM household WHERE id = ?", Date.class, hh.householdId()
        ));
        assertEquals(changesBefore, changeCount());
    }

    @Test
    void transferBeforeTargetHouseholdMoveInDateRejected() throws Exception {
        HouseholdFixture source = createOccupiedHousehold("723", LocalDate.of(2026, 1, 1), true);
        HouseholdFixture target = createOccupiedHousehold("724", LocalDate.of(2026, 6, 1), true);
        long memberId = addActiveMember(
                source.householdId(), "Thành Viên K", RelationToHead.CHILD,
                ResidenceType.PERMANENT, LocalDate.of(2026, 1, 1)
        );
        int changesBefore = changeCount();

        String body = """
                {
                  "type": "TRANSFER",
                  "changeDate": "2026-05-31",
                  "toHouseholdId": %d,
                  "relationToHead": "OTHER"
                }
                """.formatted(target.householdId());

        mockMvc.perform(post("/api/residents/{id}/changes", memberId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_DATE_RANGE"))
                .andExpect(jsonPath("$.message").value("Ngày không hợp lệ so với các biến đổi trước đó"));

        assertEquals(source.householdId(), jdbcTemplate.queryForObject(
                "SELECT household_id FROM resident WHERE id = ?", Long.class, memberId
        ));
        assertEquals(changesBefore, changeCount());
    }

    @Test
    void accountantCannotRecordChange() throws Exception {
        HouseholdFixture hh = createOccupiedHousehold("725", LocalDate.of(2026, 1, 1), true);
        long memberId = addActiveMember(
                hh.householdId(), "Thành Viên L", RelationToHead.CHILD,
                ResidenceType.PERMANENT, LocalDate.of(2026, 1, 1)
        );
        int changesBefore = changeCount();

        String body = """
                {
                  "type": "MOVE_OUT",
                  "changeDate": "2026-12-10"
                }
                """;

        mockMvc.perform(post("/api/residents/{id}/changes", memberId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        assertEquals("ACTIVE", jdbcTemplate.queryForObject(
                "SELECT status FROM resident WHERE id = ?", String.class, memberId
        ));
        assertEquals(changesBefore, changeCount());
    }

    @Test
    void lastHeadTransferEndsSourceHousehold() throws Exception {
        HouseholdFixture source = createOccupiedHousehold("726", LocalDate.of(2026, 1, 1), true);
        HouseholdFixture target = createOccupiedHousehold("727", LocalDate.of(2026, 2, 1), true);

        String body = """
                {
                  "type": "TRANSFER",
                  "changeDate": "2026-12-10",
                  "note": "Chuyển sang ở cùng người thân",
                  "toHouseholdId": %d,
                  "relationToHead": "OTHER"
                }
                """.formatted(target.householdId());

        mockMvc.perform(post("/api/residents/{id}/changes", source.headId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].type").value("TRANSFER"))
                .andExpect(jsonPath("$[0].residentId").value(source.headId()))
                .andExpect(jsonPath("$[0].householdId").value(target.householdId()))
                .andExpect(jsonPath("$[0].fromHouseholdId").value(source.householdId()))
                .andExpect(jsonPath("$[0].previousHeadId").value(nullValue()))
                .andExpect(jsonPath("$[0].relationToHead").value("OTHER"))
                .andExpect(jsonPath("$[0].changeDate").value("2026-12-10"))
                .andExpect(jsonPath("$[0].note").value("Chuyển sang ở cùng người thân"))
                .andExpect(jsonPath("$[0].recordedBy.id").value(staff.getId()));

        assertEquals(Date.valueOf(LocalDate.of(2026, 12, 10)), jdbcTemplate.queryForObject(
                "SELECT move_out_date FROM household WHERE id = ?", Date.class, source.householdId()
        ));
        assertEquals("VACANT", jdbcTemplate.queryForObject(
                "SELECT status FROM apartment WHERE id = ?", String.class, source.apartmentId()
        ));
        assertNull(jdbcTemplate.queryForObject(
                "SELECT move_out_date FROM household WHERE id = ?", Date.class, target.householdId()
        ));
        assertEquals("OCCUPIED", jdbcTemplate.queryForObject(
                "SELECT status FROM apartment WHERE id = ?", String.class, target.apartmentId()
        ));

        Map<String, Object> residentRow = jdbcTemplate.queryForMap(
                "SELECT household_id, relation_to_head, residence_type, status FROM resident WHERE id = ?",
                source.headId()
        );
        assertEquals(target.householdId(), ((Number) residentRow.get("household_id")).longValue());
        assertEquals("OTHER", residentRow.get("relation_to_head"));
        assertEquals("PERMANENT", residentRow.get("residence_type"));
        assertEquals("ACTIVE", residentRow.get("status"));

        Map<String, Object> changeRow = jdbcTemplate.queryForMap(
                """
                        SELECT household_id, from_household_id, previous_head_id, relation_to_head,
                               change_date, note, recorded_by, created_at
                        FROM residence_change
                        WHERE resident_id = ? AND type = 'TRANSFER'
                        """,
                source.headId()
        );
        assertEquals(target.householdId(), ((Number) changeRow.get("household_id")).longValue());
        assertEquals(source.householdId(), ((Number) changeRow.get("from_household_id")).longValue());
        assertNull(changeRow.get("previous_head_id"));
        assertEquals("OTHER", changeRow.get("relation_to_head"));
        assertEquals(Date.valueOf(LocalDate.of(2026, 12, 10)), changeRow.get("change_date"));
        assertEquals("Chuyển sang ở cùng người thân", changeRow.get("note"));
        assertEquals(staff.getId(), ((Number) changeRow.get("recorded_by")).longValue());
        assertNotNull(changeRow.get("created_at"));
    }

    @Test
    void lastHeadDeathBeforeMemberTransferOutRejected() throws Exception {
        HouseholdFixture source = createOccupiedHousehold("728", LocalDate.of(2026, 1, 1), true);
        long memberB = addActiveMember(
                source.householdId(), "Thành Viên B", RelationToHead.CHILD,
                ResidenceType.PERMANENT, LocalDate.of(2026, 1, 1)
        );
        HouseholdFixture target = createOccupiedHousehold("729", LocalDate.of(2026, 1, 1), true);

        String transferBody = """
                {
                  "type": "TRANSFER",
                  "changeDate": "2026-12-12",
                  "toHouseholdId": %d,
                  "relationToHead": "SPOUSE"
                }
                """.formatted(target.householdId());

        mockMvc.perform(post("/api/residents/{id}/changes", memberB)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(transferBody))
                .andExpect(status().isCreated());

        int changesBefore = changeCount();

        String deathBody = """
                {
                  "type": "DEATH",
                  "changeDate": "2026-12-11"
                }
                """;

        mockMvc.perform(post("/api/residents/{id}/changes", source.headId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(deathBody))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_DATE_RANGE"))
                .andExpect(jsonPath("$.message").value("Ngày không hợp lệ so với các biến đổi trước đó"));

        Map<String, Object> headRow = jdbcTemplate.queryForMap(
                "SELECT household_id, relation_to_head, status FROM resident WHERE id = ?",
                source.headId()
        );
        assertEquals(source.householdId(), ((Number) headRow.get("household_id")).longValue());
        assertEquals("HEAD", headRow.get("relation_to_head"));
        assertEquals("ACTIVE", headRow.get("status"));
        assertNull(jdbcTemplate.queryForObject(
                "SELECT move_out_date FROM household WHERE id = ?", Date.class, source.householdId()
        ));
        assertEquals("OCCUPIED", jdbcTemplate.queryForObject(
                "SELECT status FROM apartment WHERE id = ?", String.class, source.apartmentId()
        ));
        assertEquals(changesBefore, changeCount());
    }

    @Test
    void headDeathWithSuccessorWritesTwoRows() throws Exception {
        HouseholdFixture hh = createOccupiedHousehold("730", LocalDate.of(2026, 1, 1), true);
        long wifeId = addActiveMember(
                hh.householdId(), "Trần Thị Vợ", RelationToHead.SPOUSE,
                ResidenceType.PERMANENT, LocalDate.of(2026, 1, 1)
        );
        long childId = addActiveMember(
                hh.householdId(), "Nguyễn Văn Con", RelationToHead.CHILD,
                ResidenceType.PERMANENT, LocalDate.of(2026, 1, 1)
        );
        // Inactive member in the same household must be ignored in relations.
        long formerId = residenceTestData.resident(
                hh.householdId(), "Cựu Thành Viên", LocalDate.of(1990, 1, 1), Gender.MALE,
                null, RelationToHead.SIBLING, ResidenceType.PERMANENT, ResidentStatus.MOVED_OUT
        );
        int changesBefore = changeCount();

        String body = """
                {
                  "type": "DEATH",
                  "changeDate": "2026-12-10",
                  "note": "Chủ hộ mất, vợ kế nhiệm",
                  "newHead": {
                    "residentId": %d,
                    "relations": [
                      { "residentId": %d, "relationToHead": "CHILD" }
                    ]
                  }
                }
                """.formatted(wifeId, childId);

        mockMvc.perform(post("/api/residents/{id}/changes", hh.headId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].type").value("DEATH"))
                .andExpect(jsonPath("$[0].residentId").value(hh.headId()))
                .andExpect(jsonPath("$[0].householdId").value(hh.householdId()))
                .andExpect(jsonPath("$[0].fromHouseholdId").value(nullValue()))
                .andExpect(jsonPath("$[0].previousHeadId").value(nullValue()))
                .andExpect(jsonPath("$[0].relationToHead").value(nullValue()))
                .andExpect(jsonPath("$[0].changeDate").value("2026-12-10"))
                .andExpect(jsonPath("$[0].note").value("Chủ hộ mất, vợ kế nhiệm"))
                .andExpect(jsonPath("$[0].recordedBy.id").value(staff.getId()))
                .andExpect(jsonPath("$[1].type").value("HEAD_CHANGE"))
                .andExpect(jsonPath("$[1].residentId").value(wifeId))
                .andExpect(jsonPath("$[1].householdId").value(hh.householdId()))
                .andExpect(jsonPath("$[1].fromHouseholdId").value(nullValue()))
                .andExpect(jsonPath("$[1].previousHeadId").value(hh.headId()))
                .andExpect(jsonPath("$[1].relationToHead").value(nullValue()))
                .andExpect(jsonPath("$[1].changeDate").value("2026-12-10"))
                .andExpect(jsonPath("$[1].note").value(nullValue()))
                .andExpect(jsonPath("$[1].recordedBy.id").value(staff.getId()));

        assertEquals("DECEASED", jdbcTemplate.queryForObject(
                "SELECT status FROM resident WHERE id = ?", String.class, hh.headId()
        ));
        assertEquals("HEAD", jdbcTemplate.queryForObject(
                "SELECT relation_to_head FROM resident WHERE id = ?", String.class, wifeId
        ));
        assertEquals("ACTIVE", jdbcTemplate.queryForObject(
                "SELECT status FROM resident WHERE id = ?", String.class, wifeId
        ));
        assertEquals("CHILD", jdbcTemplate.queryForObject(
                "SELECT relation_to_head FROM resident WHERE id = ?", String.class, childId
        ));
        assertEquals("MOVED_OUT", jdbcTemplate.queryForObject(
                "SELECT status FROM resident WHERE id = ?", String.class, formerId
        ));
        assertNull(jdbcTemplate.queryForObject(
                "SELECT move_out_date FROM household WHERE id = ?", Date.class, hh.householdId()
        ));
        assertEquals("OCCUPIED", jdbcTemplate.queryForObject(
                "SELECT status FROM apartment WHERE id = ?", String.class, hh.apartmentId()
        ));

        assertEquals(changesBefore + 2, changeCount());
        List<Map<String, Object>> newChanges = jdbcTemplate.queryForList(
                """
                        SELECT id, type, resident_id, household_id, from_household_id,
                               previous_head_id, relation_to_head, change_date, note
                        FROM residence_change
                        WHERE type IN ('DEATH', 'HEAD_CHANGE')
                        ORDER BY id ASC
                        """
        );
        assertEquals(2, newChanges.size());
        long deathId = ((Number) newChanges.get(0).get("id")).longValue();
        long headChangeId = ((Number) newChanges.get(1).get("id")).longValue();
        assertTrue(headChangeId > deathId);
        assertEquals("DEATH", newChanges.get(0).get("type"));
        assertEquals(hh.headId(), ((Number) newChanges.get(0).get("resident_id")).longValue());
        assertEquals(hh.householdId(), ((Number) newChanges.get(0).get("household_id")).longValue());
        assertNull(newChanges.get(0).get("previous_head_id"));
        assertEquals("Chủ hộ mất, vợ kế nhiệm", newChanges.get(0).get("note"));
        assertEquals("HEAD_CHANGE", newChanges.get(1).get("type"));
        assertEquals(wifeId, ((Number) newChanges.get(1).get("resident_id")).longValue());
        assertEquals(hh.householdId(), ((Number) newChanges.get(1).get("household_id")).longValue());
        assertEquals(hh.headId(), ((Number) newChanges.get(1).get("previous_head_id")).longValue());
        assertNull(newChanges.get(1).get("from_household_id"));
        assertNull(newChanges.get(1).get("relation_to_head"));
        assertEquals(Date.valueOf(LocalDate.of(2026, 12, 10)), newChanges.get(1).get("change_date"));
        assertNull(newChanges.get(1).get("note"));
    }

    @Test
    void headMoveOutWithSuccessorWritesNullNoteOnDerivedHeadChange() throws Exception {
        HouseholdFixture hh = createOccupiedHousehold("730B", LocalDate.of(2026, 1, 1), true);
        long wifeId = addActiveMember(
                hh.householdId(), "Trần Thị Vợ", RelationToHead.SPOUSE,
                ResidenceType.PERMANENT, LocalDate.of(2026, 1, 1)
        );
        int changesBefore = changeCount();

        String body = """
                {
                  "type": "MOVE_OUT",
                  "changeDate": "2026-12-10",
                  "note": "Chuyển công tác vào TP.HCM",
                  "newHead": {
                    "residentId": %d,
                    "relations": []
                  }
                }
                """.formatted(wifeId);

        mockMvc.perform(post("/api/residents/{id}/changes", hh.headId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].type").value("MOVE_OUT"))
                .andExpect(jsonPath("$[0].residentId").value(hh.headId()))
                .andExpect(jsonPath("$[0].note").value("Chuyển công tác vào TP.HCM"))
                .andExpect(jsonPath("$[1].type").value("HEAD_CHANGE"))
                .andExpect(jsonPath("$[1].residentId").value(wifeId))
                .andExpect(jsonPath("$[1].previousHeadId").value(hh.headId()))
                .andExpect(jsonPath("$[1].note").value(nullValue()));

        assertEquals(changesBefore + 2, changeCount());
        List<Map<String, Object>> newChanges = jdbcTemplate.queryForList(
                """
                        SELECT type, note
                        FROM residence_change
                        WHERE type IN ('MOVE_OUT', 'HEAD_CHANGE')
                        ORDER BY id ASC
                        """
        );
        assertEquals(2, newChanges.size());
        assertEquals("MOVE_OUT", newChanges.get(0).get("type"));
        assertEquals("Chuyển công tác vào TP.HCM", newChanges.get(0).get("note"));
        assertEquals("HEAD_CHANGE", newChanges.get(1).get("type"));
        assertNull(newChanges.get(1).get("note"));
    }

    @Test
    void headTransferWithSuccessor() throws Exception {
        HouseholdFixture source = createOccupiedHousehold("731", LocalDate.of(2026, 1, 1), true);
        HouseholdFixture target = createOccupiedHousehold("732", LocalDate.of(2026, 2, 1), true);
        long wifeId = addActiveMember(
                source.householdId(), "Trần Thị Vợ", RelationToHead.SPOUSE,
                ResidenceType.PERMANENT, LocalDate.of(2026, 1, 1)
        );
        long siblingId = addActiveMember(
                source.householdId(), "Nguyễn Văn Em", RelationToHead.SIBLING,
                ResidenceType.PERMANENT, LocalDate.of(2026, 1, 1)
        );
        int changesBefore = changeCount();

        String body = """
                {
                  "type": "TRANSFER",
                  "changeDate": "2026-12-12",
                  "note": "Chuyển sang căn 732 làm con rể",
                  "toHouseholdId": %d,
                  "relationToHead": "CHILD_IN_LAW",
                  "newHead": {
                    "residentId": %d,
                    "relations": [
                      { "residentId": %d, "relationToHead": "OTHER" }
                    ]
                  }
                }
                """.formatted(target.householdId(), wifeId, siblingId);

        mockMvc.perform(post("/api/residents/{id}/changes", source.headId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].type").value("TRANSFER"))
                .andExpect(jsonPath("$[0].residentId").value(source.headId()))
                .andExpect(jsonPath("$[0].householdId").value(target.householdId()))
                .andExpect(jsonPath("$[0].fromHouseholdId").value(source.householdId()))
                .andExpect(jsonPath("$[0].previousHeadId").value(nullValue()))
                .andExpect(jsonPath("$[0].relationToHead").value("CHILD_IN_LAW"))
                .andExpect(jsonPath("$[0].changeDate").value("2026-12-12"))
                .andExpect(jsonPath("$[0].note").value("Chuyển sang căn 732 làm con rể"))
                .andExpect(jsonPath("$[1].type").value("HEAD_CHANGE"))
                .andExpect(jsonPath("$[1].residentId").value(wifeId))
                .andExpect(jsonPath("$[1].householdId").value(source.householdId()))
                .andExpect(jsonPath("$[1].fromHouseholdId").value(nullValue()))
                .andExpect(jsonPath("$[1].previousHeadId").value(source.headId()))
                .andExpect(jsonPath("$[1].relationToHead").value(nullValue()))
                .andExpect(jsonPath("$[1].changeDate").value("2026-12-12"))
                .andExpect(jsonPath("$[1].note").value(nullValue()));

        Map<String, Object> leaverRow = jdbcTemplate.queryForMap(
                "SELECT household_id, relation_to_head, residence_type, status FROM resident WHERE id = ?",
                source.headId()
        );
        assertEquals(target.householdId(), ((Number) leaverRow.get("household_id")).longValue());
        assertEquals("CHILD_IN_LAW", leaverRow.get("relation_to_head"));
        assertEquals("PERMANENT", leaverRow.get("residence_type"));
        assertEquals("ACTIVE", leaverRow.get("status"));

        assertEquals("HEAD", jdbcTemplate.queryForObject(
                "SELECT relation_to_head FROM resident WHERE id = ?", String.class, wifeId
        ));
        assertEquals("OTHER", jdbcTemplate.queryForObject(
                "SELECT relation_to_head FROM resident WHERE id = ?", String.class, siblingId
        ));
        assertNull(jdbcTemplate.queryForObject(
                "SELECT move_out_date FROM household WHERE id = ?", Date.class, source.householdId()
        ));
        assertEquals("OCCUPIED", jdbcTemplate.queryForObject(
                "SELECT status FROM apartment WHERE id = ?", String.class, source.apartmentId()
        ));

        assertEquals(changesBefore + 2, changeCount());
        List<Map<String, Object>> newChanges = jdbcTemplate.queryForList(
                """
                        SELECT id, type, resident_id, household_id, from_household_id,
                               previous_head_id, relation_to_head, note
                        FROM residence_change
                        WHERE type IN ('TRANSFER', 'HEAD_CHANGE')
                        ORDER BY id ASC
                        """
        );
        assertEquals(2, newChanges.size());
        assertTrue(((Number) newChanges.get(1).get("id")).longValue()
                > ((Number) newChanges.get(0).get("id")).longValue());
        assertEquals("TRANSFER", newChanges.get(0).get("type"));
        assertEquals(source.headId(), ((Number) newChanges.get(0).get("resident_id")).longValue());
        assertEquals(target.householdId(), ((Number) newChanges.get(0).get("household_id")).longValue());
        assertEquals(source.householdId(), ((Number) newChanges.get(0).get("from_household_id")).longValue());
        assertEquals("CHILD_IN_LAW", newChanges.get(0).get("relation_to_head"));
        assertEquals("Chuyển sang căn 732 làm con rể", newChanges.get(0).get("note"));
        assertEquals("HEAD_CHANGE", newChanges.get(1).get("type"));
        assertEquals(wifeId, ((Number) newChanges.get(1).get("resident_id")).longValue());
        assertEquals(source.householdId(), ((Number) newChanges.get(1).get("household_id")).longValue());
        assertEquals(source.headId(), ((Number) newChanges.get(1).get("previous_head_id")).longValue());
        assertNull(newChanges.get(1).get("note"));
    }

    @Test
    void headLeavingWithoutNewHeadRejected() throws Exception {
        HouseholdFixture hh = createOccupiedHousehold("733", LocalDate.of(2026, 1, 1), true);
        long wifeId = addActiveMember(
                hh.householdId(), "Trần Thị Vợ", RelationToHead.SPOUSE,
                ResidenceType.PERMANENT, LocalDate.of(2026, 1, 1)
        );
        int changesBefore = changeCount();

        String body = """
                {
                  "type": "MOVE_OUT",
                  "changeDate": "2026-12-10"
                }
                """;

        mockMvc.perform(post("/api/residents/{id}/changes", hh.headId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("NEW_HEAD_REQUIRED"))
                .andExpect(jsonPath("$.message").value("Hộ còn nhân khẩu, hãy chọn chủ hộ mới"));

        assertEquals("ACTIVE", jdbcTemplate.queryForObject(
                "SELECT status FROM resident WHERE id = ?", String.class, hh.headId()
        ));
        assertEquals("HEAD", jdbcTemplate.queryForObject(
                "SELECT relation_to_head FROM resident WHERE id = ?", String.class, hh.headId()
        ));
        assertEquals("SPOUSE", jdbcTemplate.queryForObject(
                "SELECT relation_to_head FROM resident WHERE id = ?", String.class, wifeId
        ));
        assertNull(jdbcTemplate.queryForObject(
                "SELECT move_out_date FROM household WHERE id = ?", Date.class, hh.householdId()
        ));
        assertEquals(changesBefore, changeCount());
    }

    @Test
    void relationsIncludingLeaverOrNewHeadRejected_leaver() throws Exception {
        HouseholdFixture hh = createOccupiedHousehold("734", LocalDate.of(2026, 1, 1), true);
        long wifeId = addActiveMember(
                hh.householdId(), "Trần Thị Vợ", RelationToHead.SPOUSE,
                ResidenceType.PERMANENT, LocalDate.of(2026, 1, 1)
        );
        long childId = addActiveMember(
                hh.householdId(), "Nguyễn Văn Con", RelationToHead.CHILD,
                ResidenceType.PERMANENT, LocalDate.of(2026, 1, 1)
        );
        int changesBefore = changeCount();

        String body = """
                {
                  "type": "DEATH",
                  "changeDate": "2026-12-10",
                  "newHead": {
                    "residentId": %d,
                    "relations": [
                      { "residentId": %d, "relationToHead": "CHILD" },
                      { "residentId": %d, "relationToHead": "SPOUSE" }
                    ]
                  }
                }
                """.formatted(wifeId, childId, hh.headId());

        mockMvc.perform(post("/api/residents/{id}/changes", hh.headId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_RELATIONS"))
                .andExpect(jsonPath("$.message").value("Danh sách quan hệ phải gồm đúng các nhân khẩu còn lại của hộ"));

        assertEquals("ACTIVE", jdbcTemplate.queryForObject(
                "SELECT status FROM resident WHERE id = ?", String.class, hh.headId()
        ));
        assertEquals("SPOUSE", jdbcTemplate.queryForObject(
                "SELECT relation_to_head FROM resident WHERE id = ?", String.class, wifeId
        ));
        assertEquals("CHILD", jdbcTemplate.queryForObject(
                "SELECT relation_to_head FROM resident WHERE id = ?", String.class, childId
        ));
        assertEquals(changesBefore, changeCount());
    }

    @Test
    void relationsIncludingLeaverOrNewHeadRejected_newHead() throws Exception {
        HouseholdFixture hh = createOccupiedHousehold("735", LocalDate.of(2026, 1, 1), true);
        long wifeId = addActiveMember(
                hh.householdId(), "Trần Thị Vợ", RelationToHead.SPOUSE,
                ResidenceType.PERMANENT, LocalDate.of(2026, 1, 1)
        );
        long childId = addActiveMember(
                hh.householdId(), "Nguyễn Văn Con", RelationToHead.CHILD,
                ResidenceType.PERMANENT, LocalDate.of(2026, 1, 1)
        );
        int changesBefore = changeCount();

        String body = """
                {
                  "type": "DEATH",
                  "changeDate": "2026-12-10",
                  "newHead": {
                    "residentId": %d,
                    "relations": [
                      { "residentId": %d, "relationToHead": "CHILD" },
                      { "residentId": %d, "relationToHead": "OTHER" }
                    ]
                  }
                }
                """.formatted(wifeId, childId, wifeId);

        mockMvc.perform(post("/api/residents/{id}/changes", hh.headId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_RELATIONS"))
                .andExpect(jsonPath("$.message").value("Danh sách quan hệ phải gồm đúng các nhân khẩu còn lại của hộ"));

        assertEquals("ACTIVE", jdbcTemplate.queryForObject(
                "SELECT status FROM resident WHERE id = ?", String.class, hh.headId()
        ));
        assertEquals("SPOUSE", jdbcTemplate.queryForObject(
                "SELECT relation_to_head FROM resident WHERE id = ?", String.class, wifeId
        ));
        assertEquals(changesBefore, changeCount());
    }

    @Test
    void relationsIncludingLeaverOrNewHeadRejected_otherHouseholdResident() throws Exception {
        HouseholdFixture hh = createOccupiedHousehold("736", LocalDate.of(2026, 1, 1), true);
        HouseholdFixture other = createOccupiedHousehold("737", LocalDate.of(2026, 1, 1), true);
        long wifeId = addActiveMember(
                hh.householdId(), "Trần Thị Vợ", RelationToHead.SPOUSE,
                ResidenceType.PERMANENT, LocalDate.of(2026, 1, 1)
        );
        int changesBefore = changeCount();

        String body = """
                {
                  "type": "DEATH",
                  "changeDate": "2026-12-10",
                  "newHead": {
                    "residentId": %d,
                    "relations": [
                      { "residentId": %d, "relationToHead": "OTHER" }
                    ]
                  }
                }
                """.formatted(wifeId, other.headId());

        mockMvc.perform(post("/api/residents/{id}/changes", hh.headId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_RELATIONS"))
                .andExpect(jsonPath("$.message").value("Danh sách quan hệ phải gồm đúng các nhân khẩu còn lại của hộ"));

        assertEquals("ACTIVE", jdbcTemplate.queryForObject(
                "SELECT status FROM resident WHERE id = ?", String.class, hh.headId()
        ));
        assertEquals("SPOUSE", jdbcTemplate.queryForObject(
                "SELECT relation_to_head FROM resident WHERE id = ?", String.class, wifeId
        ));
        assertEquals("HEAD", jdbcTemplate.queryForObject(
                "SELECT relation_to_head FROM resident WHERE id = ?", String.class, other.headId()
        ));
        assertEquals(changesBefore, changeCount());
    }

    @Test
    void relationsMissingMemberRejected() throws Exception {
        HouseholdFixture hh = createOccupiedHousehold("738", LocalDate.of(2026, 1, 1), true);
        long wifeId = addActiveMember(
                hh.householdId(), "Trần Thị Vợ", RelationToHead.SPOUSE,
                ResidenceType.PERMANENT, LocalDate.of(2026, 1, 1)
        );
        addActiveMember(
                hh.householdId(), "Nguyễn Văn Con", RelationToHead.CHILD,
                ResidenceType.PERMANENT, LocalDate.of(2026, 1, 1)
        );
        int changesBefore = changeCount();

        String body = """
                {
                  "type": "MOVE_OUT",
                  "changeDate": "2026-12-10",
                  "newHead": {
                    "residentId": %d,
                    "relations": []
                  }
                }
                """.formatted(wifeId);

        mockMvc.perform(post("/api/residents/{id}/changes", hh.headId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_RELATIONS"))
                .andExpect(jsonPath("$.message").value("Danh sách quan hệ phải gồm đúng các nhân khẩu còn lại của hộ"));

        assertEquals("ACTIVE", jdbcTemplate.queryForObject(
                "SELECT status FROM resident WHERE id = ?", String.class, hh.headId()
        ));
        assertEquals("SPOUSE", jdbcTemplate.queryForObject(
                "SELECT relation_to_head FROM resident WHERE id = ?", String.class, wifeId
        ));
        assertEquals(changesBefore, changeCount());
    }

    @Test
    void relationsWithHeadValueRejected() throws Exception {
        HouseholdFixture hh = createOccupiedHousehold("739", LocalDate.of(2026, 1, 1), true);
        long wifeId = addActiveMember(
                hh.householdId(), "Trần Thị Vợ", RelationToHead.SPOUSE,
                ResidenceType.PERMANENT, LocalDate.of(2026, 1, 1)
        );
        long childId = addActiveMember(
                hh.householdId(), "Nguyễn Văn Con", RelationToHead.CHILD,
                ResidenceType.PERMANENT, LocalDate.of(2026, 1, 1)
        );
        int changesBefore = changeCount();

        String body = """
                {
                  "type": "DEATH",
                  "changeDate": "2026-12-10",
                  "newHead": {
                    "residentId": %d,
                    "relations": [
                      { "residentId": %d, "relationToHead": "HEAD" }
                    ]
                  }
                }
                """.formatted(wifeId, childId);

        mockMvc.perform(post("/api/residents/{id}/changes", hh.headId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_RELATIONS"))
                .andExpect(jsonPath("$.message").value("Danh sách quan hệ phải gồm đúng các nhân khẩu còn lại của hộ"));

        assertEquals("ACTIVE", jdbcTemplate.queryForObject(
                "SELECT status FROM resident WHERE id = ?", String.class, hh.headId()
        ));
        assertEquals("SPOUSE", jdbcTemplate.queryForObject(
                "SELECT relation_to_head FROM resident WHERE id = ?", String.class, wifeId
        ));
        assertEquals("CHILD", jdbcTemplate.queryForObject(
                "SELECT relation_to_head FROM resident WHERE id = ?", String.class, childId
        ));
        assertEquals(changesBefore, changeCount());
    }

    @Test
    void relationsWithDuplicateMemberRejected() throws Exception {
        HouseholdFixture hh = createOccupiedHousehold("740", LocalDate.of(2026, 1, 1), true);
        long wifeId = addActiveMember(
                hh.householdId(), "Trần Thị Vợ", RelationToHead.SPOUSE,
                ResidenceType.PERMANENT, LocalDate.of(2026, 1, 1)
        );
        long childId = addActiveMember(
                hh.householdId(), "Nguyễn Văn Con", RelationToHead.CHILD,
                ResidenceType.PERMANENT, LocalDate.of(2026, 1, 1)
        );
        int changesBefore = changeCount();

        String body = """
                {
                  "type": "DEATH",
                  "changeDate": "2026-12-10",
                  "newHead": {
                    "residentId": %d,
                    "relations": [
                      { "residentId": %d, "relationToHead": "CHILD" },
                      { "residentId": %d, "relationToHead": "OTHER" }
                    ]
                  }
                }
                """.formatted(wifeId, childId, childId);

        mockMvc.perform(post("/api/residents/{id}/changes", hh.headId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_RELATIONS"))
                .andExpect(jsonPath("$.message").value("Danh sách quan hệ phải gồm đúng các nhân khẩu còn lại của hộ"));

        assertEquals("ACTIVE", jdbcTemplate.queryForObject(
                "SELECT status FROM resident WHERE id = ?", String.class, hh.headId()
        ));
        assertEquals(changesBefore, changeCount());
    }

    @Test
    void newHeadNotActiveMemberOfHouseholdRejected() throws Exception {
        HouseholdFixture hh = createOccupiedHousehold("741", LocalDate.of(2026, 1, 1), true);
        HouseholdFixture other = createOccupiedHousehold("742", LocalDate.of(2026, 1, 1), true);
        long wifeId = addActiveMember(
                hh.householdId(), "Trần Thị Vợ", RelationToHead.SPOUSE,
                ResidenceType.PERMANENT, LocalDate.of(2026, 1, 1)
        );
        int changesBefore = changeCount();

        // Candidate newHead is the leaver itself
        String selfBody = """
                {
                  "type": "DEATH",
                  "changeDate": "2026-12-10",
                  "newHead": {
                    "residentId": %d,
                    "relations": [
                      { "residentId": %d, "relationToHead": "SPOUSE" }
                    ]
                  }
                }
                """.formatted(hh.headId(), wifeId);

        mockMvc.perform(post("/api/residents/{id}/changes", hh.headId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(selfBody))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_RELATIONS"))
                .andExpect(jsonPath("$.message").value("Danh sách quan hệ phải gồm đúng các nhân khẩu còn lại của hộ"));

        // Candidate newHead belongs to another household
        String otherHouseholdBody = """
                {
                  "type": "DEATH",
                  "changeDate": "2026-12-10",
                  "newHead": {
                    "residentId": %d,
                    "relations": [
                      { "residentId": %d, "relationToHead": "OTHER" }
                    ]
                  }
                }
                """.formatted(other.headId(), wifeId);

        mockMvc.perform(post("/api/residents/{id}/changes", hh.headId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(otherHouseholdBody))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_RELATIONS"))
                .andExpect(jsonPath("$.message").value("Danh sách quan hệ phải gồm đúng các nhân khẩu còn lại của hộ"));

        // Candidate newHead does not exist
        String missingBody = """
                {
                  "type": "DEATH",
                  "changeDate": "2026-12-10",
                  "newHead": {
                    "residentId": 999999,
                    "relations": [
                      { "residentId": %d, "relationToHead": "OTHER" }
                    ]
                  }
                }
                """.formatted(wifeId);

        mockMvc.perform(post("/api/residents/{id}/changes", hh.headId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(missingBody))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_RELATIONS"))
                .andExpect(jsonPath("$.message").value("Danh sách quan hệ phải gồm đúng các nhân khẩu còn lại của hộ"));

        assertEquals("ACTIVE", jdbcTemplate.queryForObject(
                "SELECT status FROM resident WHERE id = ?", String.class, hh.headId()
        ));
        assertEquals("SPOUSE", jdbcTemplate.queryForObject(
                "SELECT relation_to_head FROM resident WHERE id = ?", String.class, wifeId
        ));
        assertEquals(changesBefore, changeCount());
    }

    @Test
    void headDepartureBeforeNewHeadLatestChangeRejected() throws Exception {
        HouseholdFixture hh = createOccupiedHousehold("743", LocalDate.of(2026, 1, 1), true);
        long wifeId = addActiveMember(
                hh.householdId(), "Trần Thị Vợ", RelationToHead.SPOUSE,
                ResidenceType.PERMANENT, LocalDate.of(2026, 6, 15)
        );
        int changesBefore = changeCount();

        String body = """
                {
                  "type": "MOVE_OUT",
                  "changeDate": "2026-06-14",
                  "newHead": {
                    "residentId": %d,
                    "relations": []
                  }
                }
                """.formatted(wifeId);

        mockMvc.perform(post("/api/residents/{id}/changes", hh.headId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_DATE_RANGE"))
                .andExpect(jsonPath("$.message").value("Ngày không hợp lệ so với các biến đổi trước đó"));

        assertEquals("ACTIVE", jdbcTemplate.queryForObject(
                "SELECT status FROM resident WHERE id = ?", String.class, hh.headId()
        ));
        assertEquals("SPOUSE", jdbcTemplate.queryForObject(
                "SELECT relation_to_head FROM resident WHERE id = ?", String.class, wifeId
        ));
        assertEquals(changesBefore, changeCount());
    }

    @Test
    void headChangeKeepsOldHeadWithNewRelation() throws Exception {
        HouseholdFixture hh = createOccupiedHousehold("744", LocalDate.of(2026, 1, 1), true);
        long newHeadId = addActiveMember(
                hh.householdId(), "Nguyễn Văn Con Cả", RelationToHead.CHILD,
                ResidenceType.PERMANENT, LocalDate.of(2026, 2, 1)
        );
        long siblingId = addActiveMember(
                hh.householdId(), "Nguyễn Thị Con Út", RelationToHead.CHILD,
                ResidenceType.PERMANENT, LocalDate.of(2026, 2, 1)
        );
        int changesBefore = changeCount();

        String body = """
                {
                  "type": "HEAD_CHANGE",
                  "changeDate": "2026-12-10",
                  "note": "  Bàn giao chủ hộ cho con cả  ",
                  "relations": [
                    { "residentId": %d, "relationToHead": "PARENT" },
                    { "residentId": %d, "relationToHead": "SIBLING" }
                  ]
                }
                """.formatted(hh.headId(), siblingId);

        mockMvc.perform(post("/api/residents/{id}/changes", newHeadId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].type").value("HEAD_CHANGE"))
                .andExpect(jsonPath("$[0].residentId").value(newHeadId))
                .andExpect(jsonPath("$[0].householdId").value(hh.householdId()))
                .andExpect(jsonPath("$[0].fromHouseholdId").value(nullValue()))
                .andExpect(jsonPath("$[0].previousHeadId").value(hh.headId()))
                .andExpect(jsonPath("$[0].relationToHead").value(nullValue()))
                .andExpect(jsonPath("$[0].changeDate").value("2026-12-10"))
                .andExpect(jsonPath("$[0].note").value("Bàn giao chủ hộ cho con cả"))
                .andExpect(jsonPath("$[0].recordedBy.id").value(staff.getId()))
                .andExpect(jsonPath("$[0].recordedBy.fullName").value(staff.getFullName()));

        assertEquals("PARENT", jdbcTemplate.queryForObject(
                "SELECT relation_to_head FROM resident WHERE id = ?", String.class, hh.headId()
        ));
        assertEquals("ACTIVE", jdbcTemplate.queryForObject(
                "SELECT status FROM resident WHERE id = ?", String.class, hh.headId()
        ));
        assertEquals("HEAD", jdbcTemplate.queryForObject(
                "SELECT relation_to_head FROM resident WHERE id = ?", String.class, newHeadId
        ));
        assertEquals("SIBLING", jdbcTemplate.queryForObject(
                "SELECT relation_to_head FROM resident WHERE id = ?", String.class, siblingId
        ));
        assertEquals(changesBefore + 1, changeCount());

        Map<String, Object> changeRow = jdbcTemplate.queryForMap(
                """
                        SELECT resident_id, household_id, from_household_id, previous_head_id,
                               relation_to_head, change_date, note, recorded_by, created_at
                        FROM residence_change
                        WHERE type = 'HEAD_CHANGE' AND resident_id = ?
                        """,
                newHeadId
        );
        assertEquals(newHeadId, ((Number) changeRow.get("resident_id")).longValue());
        assertEquals(hh.householdId(), ((Number) changeRow.get("household_id")).longValue());
        assertNull(changeRow.get("from_household_id"));
        assertEquals(hh.headId(), ((Number) changeRow.get("previous_head_id")).longValue());
        assertNull(changeRow.get("relation_to_head"));
        assertEquals(Date.valueOf(LocalDate.of(2026, 12, 10)), changeRow.get("change_date"));
        assertEquals("Bàn giao chủ hộ cho con cả", changeRow.get("note"));
        assertEquals(staff.getId(), ((Number) changeRow.get("recorded_by")).longValue());
        assertNotNull(changeRow.get("created_at"));
    }

    @Test
    void headChangeRelationsMissingOldHeadRejected() throws Exception {
        HouseholdFixture hh = createOccupiedHousehold("745", LocalDate.of(2026, 1, 1), true);
        long newHeadId = addActiveMember(
                hh.householdId(), "Nguyễn Văn Con Cả", RelationToHead.CHILD,
                ResidenceType.PERMANENT, LocalDate.of(2026, 2, 1)
        );
        long siblingId = addActiveMember(
                hh.householdId(), "Nguyễn Thị Con Út", RelationToHead.CHILD,
                ResidenceType.PERMANENT, LocalDate.of(2026, 2, 1)
        );
        int changesBefore = changeCount();

        String body = """
                {
                  "type": "HEAD_CHANGE",
                  "changeDate": "2026-12-10",
                  "relations": [
                    { "residentId": %d, "relationToHead": "SIBLING" }
                  ]
                }
                """.formatted(siblingId);

        mockMvc.perform(post("/api/residents/{id}/changes", newHeadId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_RELATIONS"))
                .andExpect(jsonPath("$.message").value("Danh sách quan hệ phải gồm đúng các nhân khẩu còn lại của hộ"));

        assertEquals("HEAD", jdbcTemplate.queryForObject(
                "SELECT relation_to_head FROM resident WHERE id = ?", String.class, hh.headId()
        ));
        assertEquals("CHILD", jdbcTemplate.queryForObject(
                "SELECT relation_to_head FROM resident WHERE id = ?", String.class, newHeadId
        ));
        assertEquals("CHILD", jdbcTemplate.queryForObject(
                "SELECT relation_to_head FROM resident WHERE id = ?", String.class, siblingId
        ));
        assertEquals(changesBefore, changeCount());
    }

    @Test
    void headChangeOnCurrentHeadRejected() throws Exception {
        HouseholdFixture hh = createOccupiedHousehold("746", LocalDate.of(2026, 1, 1), true);
        long wifeId = addActiveMember(
                hh.householdId(), "Trần Thị Vợ", RelationToHead.SPOUSE,
                ResidenceType.PERMANENT, LocalDate.of(2026, 1, 1)
        );
        int changesBefore = changeCount();

        String body = """
                {
                  "type": "HEAD_CHANGE",
                  "changeDate": "2026-12-10",
                  "relations": [
                    { "residentId": %d, "relationToHead": "SPOUSE" }
                  ]
                }
                """.formatted(wifeId);

        mockMvc.perform(post("/api/residents/{id}/changes", hh.headId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("BUSINESS_RULE_VIOLATION"))
                .andExpect(jsonPath("$.message").value("Nhân khẩu đã là chủ hộ"));

        assertEquals("HEAD", jdbcTemplate.queryForObject(
                "SELECT relation_to_head FROM resident WHERE id = ?", String.class, hh.headId()
        ));
        assertEquals(changesBefore, changeCount());
    }

    @Test
    void headChangeBeforeNewHeadLatestChangeRejected() throws Exception {
        HouseholdFixture hh = createOccupiedHousehold("747", LocalDate.of(2026, 1, 1), true);
        long newHeadId = addActiveMember(
                hh.householdId(), "Nguyễn Văn Con", RelationToHead.CHILD,
                ResidenceType.PERMANENT, LocalDate.of(2026, 6, 15)
        );
        int changesBefore = changeCount();

        String body = """
                {
                  "type": "HEAD_CHANGE",
                  "changeDate": "2026-06-14",
                  "relations": [
                    { "residentId": %d, "relationToHead": "PARENT" }
                  ]
                }
                """.formatted(hh.headId());

        mockMvc.perform(post("/api/residents/{id}/changes", newHeadId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_DATE_RANGE"))
                .andExpect(jsonPath("$.message").value("Ngày không hợp lệ so với các biến đổi trước đó"));

        assertEquals("HEAD", jdbcTemplate.queryForObject(
                "SELECT relation_to_head FROM resident WHERE id = ?", String.class, hh.headId()
        ));
        assertEquals("CHILD", jdbcTemplate.queryForObject(
                "SELECT relation_to_head FROM resident WHERE id = ?", String.class, newHeadId
        ));
        assertEquals(changesBefore, changeCount());
    }

    @Test
    void headChangeBeforeOldHeadLatestChangeRejected() throws Exception {
        HouseholdFixture hh = createOccupiedHousehold("748", LocalDate.of(2026, 1, 1), true);
        long newHeadId = addActiveMember(
                hh.householdId(), "Nguyễn Văn Con", RelationToHead.CHILD,
                ResidenceType.PERMANENT, LocalDate.of(2026, 2, 1)
        );
        // Add a later change event on the current head (e.g. an earlier HEAD_CHANGE on 2026-08-20)
        residenceTestData.change(
                hh.headId(),
                ResidenceChangeType.HEAD_CHANGE,
                hh.householdId(),
                null,
                newHeadId,
                null,
                LocalDate.of(2026, 8, 20),
                staff.getId()
        );
        int changesBefore = changeCount();

        String body = """
                {
                  "type": "HEAD_CHANGE",
                  "changeDate": "2026-08-19",
                  "relations": [
                    { "residentId": %d, "relationToHead": "PARENT" }
                  ]
                }
                """.formatted(hh.headId());

        mockMvc.perform(post("/api/residents/{id}/changes", newHeadId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_DATE_RANGE"))
                .andExpect(jsonPath("$.message").value("Ngày không hợp lệ so với các biến đổi trước đó"));

        assertEquals("HEAD", jdbcTemplate.queryForObject(
                "SELECT relation_to_head FROM resident WHERE id = ?", String.class, hh.headId()
        ));
        assertEquals("CHILD", jdbcTemplate.queryForObject(
                "SELECT relation_to_head FROM resident WHERE id = ?", String.class, newHeadId
        ));
        assertEquals(changesBefore, changeCount());
    }

    @Test
    void headChangeMissingRelationsIs400() throws Exception {
        int changesBefore = changeCount();

        // Use non-existent residentId to prove field validation runs before hitting DB
        String body = """
                {
                  "type": "HEAD_CHANGE",
                  "changeDate": "2026-12-10"
                }
                """;

        mockMvc.perform(post("/api/residents/{id}/changes", 999999L)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors", hasSize(1)))
                .andExpect(jsonPath("$.errors[0].field").value("relations"))
                .andExpect(jsonPath("$.errors[0].message").value("Không được để trống"));

        assertEquals(changesBefore, changeCount());
    }

    @Test
    void headChangeWithForbiddenFieldsIs400() throws Exception {
        HouseholdFixture hh = createOccupiedHousehold("749", LocalDate.of(2026, 1, 1), true);
        int changesBefore = changeCount();

        String body = """
                {
                  "type": "HEAD_CHANGE",
                  "changeDate": "2026-12-10",
                  "toHouseholdId": %d,
                  "relationToHead": "SPOUSE",
                  "newHead": {
                    "residentId": %d,
                    "relations": []
                  },
                  "relations": []
                }
                """.formatted(hh.householdId(), hh.headId());

        mockMvc.perform(post("/api/residents/{id}/changes", 999999L)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors", hasSize(3)))
                .andExpect(jsonPath("$.errors[*].field", containsInAnyOrder(
                        "toHouseholdId", "relationToHead", "newHead"
                )))
                .andExpect(jsonPath("$.errors[0].message").value("Trường này không dùng cho trường hợp này"))
                .andExpect(jsonPath("$.errors[1].message").value("Trường này không dùng cho trường hợp này"))
                .andExpect(jsonPath("$.errors[2].message").value("Trường này không dùng cho trường hợp này"));

        assertEquals(changesBefore, changeCount());
    }
}
