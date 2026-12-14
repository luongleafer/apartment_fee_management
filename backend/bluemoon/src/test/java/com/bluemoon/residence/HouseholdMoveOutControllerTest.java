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
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class HouseholdMoveOutControllerTest {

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

    private UserAccount staff;
    private String staffToken;
    private String accountantToken;

    @BeforeEach
    void setUp() {
        residenceTestData.clean();
        userAccountRepository.deleteAll();
        staff = testUsers.create("staff_mo", Role.STAFF, AccountStatus.ACTIVE, false);
        UserAccount accountant = testUsers.create("acc_mo", Role.ACCOUNTANT, AccountStatus.ACTIVE, false);
        staffToken = testUsers.tokenFor(staff);
        accountantToken = testUsers.tokenFor(accountant);
    }

    @AfterEach
    void tearDown() {
        residenceTestData.clean();
    }

    private int changeCount() {
        Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM residence_change", Integer.class);
        return count != null ? count : 0;
    }

    @Test
    void moveOutMarksEveryActiveMember() throws Exception {
        long aptId = residenceTestData.apartment("801");
        jdbcTemplate.update("UPDATE apartment SET status = 'OCCUPIED' WHERE id = ?", aptId);
        long householdId = residenceTestData.household(aptId, LocalDate.of(2026, 1, 1), null);
        long headId = residenceTestData.resident(
                householdId, "Trần Văn Chủ", LocalDate.of(1980, 1, 1), Gender.MALE,
                null, RelationToHead.HEAD, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );
        long spouseId = residenceTestData.resident(
                householdId, "Nguyễn Thị Vợ", LocalDate.of(1982, 2, 2), Gender.FEMALE,
                null, RelationToHead.SPOUSE, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );
        long childId = residenceTestData.resident(
                householdId, "Trần Văn Con", LocalDate.of(2015, 3, 3), Gender.MALE,
                null, RelationToHead.CHILD, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );
        long deceasedId = residenceTestData.resident(
                householdId, "Trần Văn Ông", LocalDate.of(1945, 4, 4), Gender.MALE,
                null, RelationToHead.PARENT, ResidenceType.PERMANENT, ResidentStatus.DECEASED
        );
        residenceTestData.change(
                headId, ResidenceChangeType.MOVE_IN, householdId, null, null,
                RelationToHead.HEAD, LocalDate.of(2026, 1, 1), staff.getId()
        );
        residenceTestData.change(
                spouseId, ResidenceChangeType.MOVE_IN, householdId, null, null,
                RelationToHead.SPOUSE, LocalDate.of(2026, 1, 1), staff.getId()
        );
        residenceTestData.change(
                childId, ResidenceChangeType.MOVE_IN, householdId, null, null,
                RelationToHead.CHILD, LocalDate.of(2026, 1, 1), staff.getId()
        );

        String body = """
                {
                  "moveOutDate": "2026-12-13",
                  "note": "  Cả nhà chuyển sang quận Cầu Giấy  "
                }
                """;

        mockMvc.perform(post("/api/households/{id}/move-out", householdId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(householdId))
                .andExpect(jsonPath("$.apartmentId").value(aptId))
                .andExpect(jsonPath("$.apartmentCode").value("801"))
                .andExpect(jsonPath("$.moveInDate").value("2026-01-01"))
                .andExpect(jsonPath("$.moveOutDate").value("2026-12-13"))
                .andExpect(jsonPath("$.head").value(nullValue()))
                .andExpect(jsonPath("$.activeMemberCount").value(0))
                .andExpect(jsonPath("$.members", hasSize(0)));

        assertEquals(Date.valueOf(LocalDate.of(2026, 12, 13)), jdbcTemplate.queryForObject(
                "SELECT move_out_date FROM household WHERE id = ?", Date.class, householdId
        ));
        assertEquals("VACANT", jdbcTemplate.queryForObject(
                "SELECT status FROM apartment WHERE id = ?", String.class, aptId
        ));

        for (long activeId : List.of(headId, spouseId, childId)) {
            assertEquals("MOVED_OUT", jdbcTemplate.queryForObject(
                    "SELECT status FROM resident WHERE id = ?", String.class, activeId
            ));
            Map<String, Object> changeRow = jdbcTemplate.queryForMap(
                    """
                            SELECT household_id, from_household_id, previous_head_id, relation_to_head,
                                   change_date, note, recorded_by, created_at
                            FROM residence_change
                            WHERE resident_id = ? AND type = 'MOVE_OUT'
                            """,
                    activeId
            );
            assertEquals(householdId, ((Number) changeRow.get("household_id")).longValue());
            assertNull(changeRow.get("from_household_id"));
            assertNull(changeRow.get("previous_head_id"));
            assertNull(changeRow.get("relation_to_head"));
            assertEquals(Date.valueOf(LocalDate.of(2026, 12, 13)), changeRow.get("change_date"));
            assertEquals("Cả nhà chuyển sang quận Cầu Giấy", changeRow.get("note"));
            assertEquals(staff.getId(), ((Number) changeRow.get("recorded_by")).longValue());
            assertNotNull(changeRow.get("created_at"));
        }

        // Already-deceased resident stays DECEASED and does not receive a MOVE_OUT row.
        assertEquals("DECEASED", jdbcTemplate.queryForObject(
                "SELECT status FROM resident WHERE id = ?", String.class, deceasedId
        ));
        assertEquals(0, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM residence_change WHERE resident_id = ? AND type = 'MOVE_OUT'",
                Integer.class,
                deceasedId
        ));
    }

    @Test
    void moveOutBeforeLatestChangeRejected() throws Exception {
        long aptId = residenceTestData.apartment("802");
        jdbcTemplate.update("UPDATE apartment SET status = 'OCCUPIED' WHERE id = ?", aptId);
        long householdId = residenceTestData.household(aptId, LocalDate.of(2026, 1, 1), null);
        long headId = residenceTestData.resident(
                householdId, "Chủ Hộ 802", LocalDate.of(1980, 1, 1), Gender.MALE,
                null, RelationToHead.HEAD, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );
        long childId = residenceTestData.resident(
                householdId, "Con Hộ 802", LocalDate.of(2026, 12, 10), Gender.FEMALE,
                null, RelationToHead.CHILD, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );
        residenceTestData.change(
                headId, ResidenceChangeType.MOVE_IN, householdId, null, null,
                RelationToHead.HEAD, LocalDate.of(2026, 1, 1), staff.getId()
        );
        residenceTestData.change(
                childId, ResidenceChangeType.BIRTH, householdId, null, null,
                RelationToHead.CHILD, LocalDate.of(2026, 12, 10), staff.getId()
        );
        int changesBefore = changeCount();

        String body = """
                {
                  "moveOutDate": "2026-12-09",
                  "note": null
                }
                """;

        mockMvc.perform(post("/api/households/{id}/move-out", householdId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_DATE_RANGE"))
                .andExpect(jsonPath("$.message").value("Ngày không hợp lệ so với các biến đổi trước đó"));

        assertNull(jdbcTemplate.queryForObject(
                "SELECT move_out_date FROM household WHERE id = ?", Date.class, householdId
        ));
        assertEquals("OCCUPIED", jdbcTemplate.queryForObject(
                "SELECT status FROM apartment WHERE id = ?", String.class, aptId
        ));
        assertEquals("ACTIVE", jdbcTemplate.queryForObject(
                "SELECT status FROM resident WHERE id = ?", String.class, headId
        ));
        assertEquals("ACTIVE", jdbcTemplate.queryForObject(
                "SELECT status FROM resident WHERE id = ?", String.class, childId
        ));
        assertEquals(changesBefore, changeCount());
    }

    @Test
    void moveOutBeforeMemberTransferredOutRejected() throws Exception {
        long apt1 = residenceTestData.apartment("803");
        jdbcTemplate.update("UPDATE apartment SET status = 'OCCUPIED' WHERE id = ?", apt1);
        long hh1 = residenceTestData.household(apt1, LocalDate.of(2026, 1, 1), null);
        long head1 = residenceTestData.resident(
                hh1, "Chủ Hộ 803", LocalDate.of(1980, 1, 1), Gender.MALE,
                null, RelationToHead.HEAD, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );
        residenceTestData.change(
                head1, ResidenceChangeType.MOVE_IN, hh1, null, null,
                RelationToHead.HEAD, LocalDate.of(2026, 1, 1), staff.getId()
        );

        long apt2 = residenceTestData.apartment("804");
        jdbcTemplate.update("UPDATE apartment SET status = 'OCCUPIED' WHERE id = ?", apt2);
        long hh2 = residenceTestData.household(apt2, LocalDate.of(2026, 1, 1), null);
        long transferredMember = residenceTestData.resident(
                hh2, "Thành Viên Đã Chuyển", LocalDate.of(1998, 1, 1), Gender.FEMALE,
                null, RelationToHead.SPOUSE, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );
        residenceTestData.change(
                transferredMember, ResidenceChangeType.TRANSFER, hh2, hh1, null,
                RelationToHead.SPOUSE, LocalDate.of(2026, 12, 12), staff.getId()
        );
        int changesBefore = changeCount();

        String body = """
                {
                  "moveOutDate": "2026-12-11",
                  "note": null
                }
                """;

        mockMvc.perform(post("/api/households/{id}/move-out", hh1)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_DATE_RANGE"))
                .andExpect(jsonPath("$.message").value("Ngày không hợp lệ so với các biến đổi trước đó"));

        assertNull(jdbcTemplate.queryForObject(
                "SELECT move_out_date FROM household WHERE id = ?", Date.class, hh1
        ));
        assertEquals("OCCUPIED", jdbcTemplate.queryForObject(
                "SELECT status FROM apartment WHERE id = ?", String.class, apt1
        ));
        assertEquals("ACTIVE", jdbcTemplate.queryForObject(
                "SELECT status FROM resident WHERE id = ?", String.class, head1
        ));
        assertEquals(changesBefore, changeCount());
    }

    @Test
    void moveOutEndedHouseholdRejected() throws Exception {
        long aptId = residenceTestData.apartment("805");
        long endedHouseholdId = residenceTestData.household(
                aptId, LocalDate.of(2025, 1, 1), LocalDate.of(2025, 12, 31)
        );
        int changesBefore = changeCount();

        String body = """
                {
                  "moveOutDate": "2026-12-10",
                  "note": null
                }
                """;

        mockMvc.perform(post("/api/households/{id}/move-out", endedHouseholdId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("HOUSEHOLD_ENDED"))
                .andExpect(jsonPath("$.message").value("Hộ đã chuyển đi, không thể thay đổi"));

        assertEquals(Date.valueOf(LocalDate.of(2025, 12, 31)), jdbcTemplate.queryForObject(
                "SELECT move_out_date FROM household WHERE id = ?", Date.class, endedHouseholdId
        ));
        assertEquals(changesBefore, changeCount());
    }

    @Test
    void moveOutUnknownHouseholdIs404() throws Exception {
        String body = """
                {
                  "moveOutDate": "2026-12-10",
                  "note": null
                }
                """;

        mockMvc.perform(post("/api/households/{id}/move-out", 999999L)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Không tìm thấy hộ"));
    }

    @Test
    void accountantCannotMoveOutHousehold() throws Exception {
        long aptId = residenceTestData.apartment("806");
        jdbcTemplate.update("UPDATE apartment SET status = 'OCCUPIED' WHERE id = ?", aptId);
        long householdId = residenceTestData.household(aptId, LocalDate.of(2026, 1, 1), null);
        long headId = residenceTestData.resident(
                householdId, "Chủ Hộ 806", LocalDate.of(1980, 1, 1), Gender.MALE,
                null, RelationToHead.HEAD, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );
        int changesBefore = changeCount();

        String body = """
                {
                  "moveOutDate": "2026-12-10",
                  "note": null
                }
                """;

        mockMvc.perform(post("/api/households/{id}/move-out", householdId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        assertNull(jdbcTemplate.queryForObject(
                "SELECT move_out_date FROM household WHERE id = ?", Date.class, householdId
        ));
        assertEquals("ACTIVE", jdbcTemplate.queryForObject(
                "SELECT status FROM resident WHERE id = ?", String.class, headId
        ));
        assertEquals(changesBefore, changeCount());
    }
}
