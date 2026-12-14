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
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import org.springframework.test.web.servlet.MvcResult;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.containsInAnyOrder;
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
class ExistingResidentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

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

    @BeforeEach
    void setUp() {
        residenceTestData.clean();
        userAccountRepository.deleteAll();
        staff = testUsers.create("staff_exist", Role.STAFF, AccountStatus.ACTIVE, false);
        staffToken = testUsers.tokenFor(staff);
    }

    @AfterEach
    void tearDown() {
        residenceTestData.clean();
    }

    private record HouseholdFixture(long apartmentId, long householdId, long headId) {
    }

    private HouseholdFixture createOccupiedHousehold(
            String aptCode,
            String headName,
            LocalDate moveInDate,
            ResidenceType residenceType
    ) {
        long aptId = residenceTestData.apartment(aptCode);
        jdbcTemplate.update("UPDATE apartment SET status = 'OCCUPIED' WHERE id = ?", aptId);
        long householdId = residenceTestData.household(aptId, moveInDate, null);
        long headId = residenceTestData.resident(
                householdId,
                headName,
                LocalDate.of(1980, 1, 1),
                Gender.MALE,
                null,
                RelationToHead.HEAD,
                residenceType,
                ResidentStatus.ACTIVE
        );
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
        return new HouseholdFixture(aptId, householdId, headId);
    }

    private long addMember(
            long householdId,
            String name,
            LocalDate dob,
            RelationToHead relation,
            ResidenceType residenceType,
            ResidentStatus status,
            LocalDate moveInDate
    ) {
        long memberId = residenceTestData.resident(
                householdId,
                name,
                dob,
                Gender.FEMALE,
                null,
                relation,
                residenceType,
                status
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

    private int countRows(String table) {
        Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
        return count != null ? count : 0;
    }

    private String apartmentStatus(long apartmentId) {
        return jdbcTemplate.queryForObject(
                "SELECT status FROM apartment WHERE id = ?",
                String.class,
                apartmentId
        );
    }

    private Map<String, Object> residentRow(long residentId) {
        return jdbcTemplate.queryForMap(
                """
                        SELECT household_id, relation_to_head, residence_type, status
                        FROM resident
                        WHERE id = ?
                        """,
                residentId
        );
    }

    private LocalDate householdMoveOutDate(long householdId) {
        Date date = jdbcTemplate.queryForObject(
                "SELECT move_out_date FROM household WHERE id = ?",
                Date.class,
                householdId
        );
        return date != null ? date.toLocalDate() : null;
    }

    @Test
    void memberBecomesHeadOfNewHousehold() throws Exception {
        HouseholdFixture h601 = createOccupiedHousehold(
                "601", "Nguyễn Văn A", LocalDate.of(2026, 1, 10), ResidenceType.PERMANENT
        );
        long childId = addMember(
                h601.householdId(),
                "Nguyễn Văn C",
                LocalDate.of(2000, 6, 15),
                RelationToHead.CHILD,
                ResidenceType.TEMPORARY,
                ResidentStatus.ACTIVE,
                LocalDate.of(2026, 1, 10)
        );
        long apt702 = residenceTestData.apartment("702");
        int changesBefore = countRows("residence_change");

        String body = """
                {
                  "apartmentId": %d,
                  "moveInDate": "2026-12-10",
                  "note": "  Ra ở riêng  ",
                  "head": {
                    "residentId": %d
                  }
                }
                """.formatted(apt702, childId);

        MvcResult result = mockMvc.perform(post("/api/households")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.apartmentId").value(apt702))
                .andExpect(jsonPath("$.apartmentCode").value("702"))
                .andExpect(jsonPath("$.moveInDate").value("2026-12-10"))
                .andExpect(jsonPath("$.moveOutDate").value(nullValue()))
                .andExpect(jsonPath("$.head.id").value(childId))
                .andExpect(jsonPath("$.head.fullName").value("Nguyễn Văn C"))
                .andExpect(jsonPath("$.activeMemberCount").value(1))
                .andExpect(jsonPath("$.members", hasSize(1)))
                .andExpect(jsonPath("$.members[0].id").value(childId))
                .andExpect(jsonPath("$.members[0].relationToHead").value("HEAD"))
                .andExpect(jsonPath("$.members[0].residenceType").value("TEMPORARY"))
                .andExpect(jsonPath("$.members[0].status").value("ACTIVE"))
                .andReturn();

        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        long newHouseholdId = json.get("id").asLong();

        assertEquals("OCCUPIED", apartmentStatus(apt702));
        assertEquals("OCCUPIED", apartmentStatus(h601.apartmentId()));
        assertNull(householdMoveOutDate(h601.householdId()));
        assertNull(householdMoveOutDate(newHouseholdId));

        Map<String, Object> childRow = residentRow(childId);
        assertEquals(newHouseholdId, ((Number) childRow.get("household_id")).longValue());
        assertEquals("HEAD", childRow.get("relation_to_head"));
        assertEquals("TEMPORARY", childRow.get("residence_type"));
        assertEquals("ACTIVE", childRow.get("status"));

        Map<String, Object> oldHeadRow = residentRow(h601.headId());
        assertEquals(h601.householdId(), ((Number) oldHeadRow.get("household_id")).longValue());
        assertEquals("HEAD", oldHeadRow.get("relation_to_head"));
        assertEquals("ACTIVE", oldHeadRow.get("status"));

        assertEquals(changesBefore + 1, countRows("residence_change"));
        Map<String, Object> transferRow = jdbcTemplate.queryForMap(
                """
                        SELECT resident_id, type, household_id, from_household_id, previous_head_id,
                               relation_to_head, change_date, note, recorded_by, created_at
                        FROM residence_change
                        ORDER BY id DESC
                        LIMIT 1
                        """
        );
        assertEquals(childId, ((Number) transferRow.get("resident_id")).longValue());
        assertEquals("TRANSFER", transferRow.get("type"));
        assertEquals(newHouseholdId, ((Number) transferRow.get("household_id")).longValue());
        assertEquals(h601.householdId(), ((Number) transferRow.get("from_household_id")).longValue());
        assertNull(transferRow.get("previous_head_id"));
        assertEquals("HEAD", transferRow.get("relation_to_head"));
        assertEquals(LocalDate.of(2026, 12, 10), ((Date) transferRow.get("change_date")).toLocalDate());
        assertEquals("Ra ở riêng", transferRow.get("note"));
        assertEquals(staff.getId(), ((Number) transferRow.get("recorded_by")).longValue());
        Timestamp createdAt = (Timestamp) transferRow.get("created_at");
        assertNotNull(createdAt);
        assertEquals(0, createdAt.getNanos());
    }

    @Test
    void wholeFamilyMovesInsideBuilding() throws Exception {
        HouseholdFixture h601 = createOccupiedHousehold(
                "601", "Trần Văn A", LocalDate.of(2026, 1, 10), ResidenceType.PERMANENT
        );
        long wifeId = addMember(
                h601.householdId(),
                "Lê Thị W",
                LocalDate.of(1983, 4, 20),
                RelationToHead.SPOUSE,
                ResidenceType.PERMANENT,
                ResidentStatus.ACTIVE,
                LocalDate.of(2026, 1, 10)
        );
        long apt702 = residenceTestData.apartment("702");
        int changesBefore = countRows("residence_change");

        String createBody = """
                {
                  "apartmentId": %d,
                  "moveInDate": "2026-12-10",
                  "note": "Chuyển cả nhà sang 702",
                  "head": {
                    "residentId": %d,
                    "newHead": {
                      "residentId": %d,
                      "relations": []
                    }
                  }
                }
                """.formatted(apt702, h601.headId(), wifeId);

        MvcResult createResult = mockMvc.perform(post("/api/households")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.apartmentId").value(apt702))
                .andExpect(jsonPath("$.head.id").value(h601.headId()))
                .andExpect(jsonPath("$.activeMemberCount").value(1))
                .andReturn();

        long h702Id = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

        assertEquals("OCCUPIED", apartmentStatus(apt702));
        assertEquals("OCCUPIED", apartmentStatus(h601.apartmentId()));
        assertNull(householdMoveOutDate(h601.householdId()));

        Map<String, Object> headAfterStep1 = residentRow(h601.headId());
        assertEquals(h702Id, ((Number) headAfterStep1.get("household_id")).longValue());
        assertEquals("HEAD", headAfterStep1.get("relation_to_head"));
        assertEquals("ACTIVE", headAfterStep1.get("status"));

        Map<String, Object> wifeAfterStep1 = residentRow(wifeId);
        assertEquals(h601.householdId(), ((Number) wifeAfterStep1.get("household_id")).longValue());
        assertEquals("HEAD", wifeAfterStep1.get("relation_to_head"));
        assertEquals("ACTIVE", wifeAfterStep1.get("status"));

        assertEquals(changesBefore + 2, countRows("residence_change"));
        List<Map<String, Object>> step1Logs = jdbcTemplate.queryForList(
                """
                        SELECT resident_id, type, household_id, from_household_id, previous_head_id,
                               relation_to_head, change_date, note
                        FROM residence_change
                        ORDER BY id ASC
                        """
        );
        Map<String, Object> transferLog = step1Logs.get(changesBefore);
        assertEquals(h601.headId(), ((Number) transferLog.get("resident_id")).longValue());
        assertEquals("TRANSFER", transferLog.get("type"));
        assertEquals(h702Id, ((Number) transferLog.get("household_id")).longValue());
        assertEquals(h601.householdId(), ((Number) transferLog.get("from_household_id")).longValue());
        assertNull(transferLog.get("previous_head_id"));
        assertEquals("HEAD", transferLog.get("relation_to_head"));
        assertEquals(LocalDate.of(2026, 12, 10), ((Date) transferLog.get("change_date")).toLocalDate());
        assertEquals("Chuyển cả nhà sang 702", transferLog.get("note"));

        Map<String, Object> headChangeLog = step1Logs.get(changesBefore + 1);
        assertEquals(wifeId, ((Number) headChangeLog.get("resident_id")).longValue());
        assertEquals("HEAD_CHANGE", headChangeLog.get("type"));
        assertEquals(h601.householdId(), ((Number) headChangeLog.get("household_id")).longValue());
        assertNull(headChangeLog.get("from_household_id"));
        assertEquals(h601.headId(), ((Number) headChangeLog.get("previous_head_id")).longValue());
        assertNull(headChangeLog.get("relation_to_head"));
        assertEquals(LocalDate.of(2026, 12, 10), ((Date) headChangeLog.get("change_date")).toLocalDate());
        assertNull(headChangeLog.get("note"));

        // Step 2: Wife (now head and last active member of 601) transfers to 702 as SPOUSE
        String transferWifeBody = """
                {
                  "type": "TRANSFER",
                  "changeDate": "2026-12-10",
                  "note": "Chuyển sang ở cùng chồng",
                  "toHouseholdId": %d,
                  "relationToHead": "SPOUSE"
                }
                """.formatted(h702Id);

        mockMvc.perform(post("/api/residents/{id}/changes", wifeId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(transferWifeBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].type").value("TRANSFER"))
                .andExpect(jsonPath("$[0].residentId").value(wifeId))
                .andExpect(jsonPath("$[0].householdId").value(h702Id))
                .andExpect(jsonPath("$[0].fromHouseholdId").value(h601.householdId()))
                .andExpect(jsonPath("$[0].relationToHead").value("SPOUSE"));

        assertEquals(LocalDate.of(2026, 12, 10), householdMoveOutDate(h601.householdId()));
        assertEquals("VACANT", apartmentStatus(h601.apartmentId()));
        assertEquals("OCCUPIED", apartmentStatus(apt702));
        assertNull(householdMoveOutDate(h702Id));

        Map<String, Object> wifeAfterStep2 = residentRow(wifeId);
        assertEquals(h702Id, ((Number) wifeAfterStep2.get("household_id")).longValue());
        assertEquals("SPOUSE", wifeAfterStep2.get("relation_to_head"));
        assertEquals("ACTIVE", wifeAfterStep2.get("status"));
        assertEquals(changesBefore + 3, countRows("residence_change"));
    }

    @Test
    void lastHeadMovingToNewHouseholdEndsOldOne() throws Exception {
        HouseholdFixture h601 = createOccupiedHousehold(
                "601", "Phạm Văn A", LocalDate.of(2026, 2, 1), ResidenceType.PERMANENT
        );
        long apt702 = residenceTestData.apartment("702");
        int changesBefore = countRows("residence_change");

        String body = """
                {
                  "apartmentId": %d,
                  "moveInDate": "2026-12-10",
                  "note": "Đổi sang căn rộng hơn",
                  "head": {
                    "residentId": %d
                  }
                }
                """.formatted(apt702, h601.headId());

        MvcResult result = mockMvc.perform(post("/api/households")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.apartmentId").value(apt702))
                .andExpect(jsonPath("$.head.id").value(h601.headId()))
                .andExpect(jsonPath("$.activeMemberCount").value(1))
                .andReturn();

        long h702Id = objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();

        assertEquals(LocalDate.of(2026, 12, 10), householdMoveOutDate(h601.householdId()));
        assertEquals("VACANT", apartmentStatus(h601.apartmentId()));
        assertEquals("OCCUPIED", apartmentStatus(apt702));
        assertNull(householdMoveOutDate(h702Id));

        Map<String, Object> headRow = residentRow(h601.headId());
        assertEquals(h702Id, ((Number) headRow.get("household_id")).longValue());
        assertEquals("HEAD", headRow.get("relation_to_head"));
        assertEquals("ACTIVE", headRow.get("status"));

        assertEquals(changesBefore + 1, countRows("residence_change"));
        Map<String, Object> transferRow = jdbcTemplate.queryForMap(
                """
                        SELECT resident_id, type, household_id, from_household_id, previous_head_id,
                               relation_to_head, change_date
                        FROM residence_change
                        ORDER BY id DESC
                        LIMIT 1
                        """
        );
        assertEquals(h601.headId(), ((Number) transferRow.get("resident_id")).longValue());
        assertEquals("TRANSFER", transferRow.get("type"));
        assertEquals(h702Id, ((Number) transferRow.get("household_id")).longValue());
        assertEquals(h601.householdId(), ((Number) transferRow.get("from_household_id")).longValue());
        assertNull(transferRow.get("previous_head_id"));
        assertEquals("HEAD", transferRow.get("relation_to_head"));
        assertEquals(LocalDate.of(2026, 12, 10), ((Date) transferRow.get("change_date")).toLocalDate());
    }

    @Test
    void existingHeadWithPersonFieldsIs400() throws Exception {
        HouseholdFixture h601 = createOccupiedHousehold(
                "601", "Trần Văn A", LocalDate.of(2026, 1, 10), ResidenceType.PERMANENT
        );
        long apt702 = residenceTestData.apartment("702");
        int householdsBefore = countRows("household");
        int changesBefore = countRows("residence_change");

        String body = """
                {
                  "apartmentId": %d,
                  "moveInDate": "2026-12-10",
                  "head": {
                    "residentId": %d,
                    "fullName": "Tên thừa",
                    "dateOfBirth": "1990-01-01",
                    "gender": "MALE",
                    "idNumber": "001090000001"
                  }
                }
                """.formatted(apt702, h601.headId());

        mockMvc.perform(post("/api/households")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors", hasSize(4)))
                .andExpect(jsonPath("$.errors[*].field", containsInAnyOrder(
                        "head.fullName", "head.dateOfBirth", "head.gender", "head.idNumber"
                )))
                .andExpect(jsonPath("$.errors[*].message", containsInAnyOrder(
                        "Trường này không dùng cho trường hợp này",
                        "Trường này không dùng cho trường hợp này",
                        "Trường này không dùng cho trường hợp này",
                        "Trường này không dùng cho trường hợp này"
                )));

        assertEquals(householdsBefore, countRows("household"));
        assertEquals(changesBefore, countRows("residence_change"));
        assertEquals("VACANT", apartmentStatus(apt702));
        assertEquals(h601.householdId(), ((Number) residentRow(h601.headId()).get("household_id")).longValue());
    }

    @Test
    void existingActiveHeadWithResidenceTypeIs400() throws Exception {
        HouseholdFixture h601 = createOccupiedHousehold(
                "601", "Trần Văn A", LocalDate.of(2026, 1, 10), ResidenceType.PERMANENT
        );
        long apt702 = residenceTestData.apartment("702");
        int householdsBefore = countRows("household");
        int changesBefore = countRows("residence_change");

        String body = """
                {
                  "apartmentId": %d,
                  "moveInDate": "2026-12-10",
                  "head": {
                    "residentId": %d,
                    "residenceType": "TEMPORARY",
                    "temporaryResidence": {
                      "toDate": "2027-06-30",
                      "reason": "Thuê"
                    }
                  }
                }
                """.formatted(apt702, h601.headId());

        mockMvc.perform(post("/api/households")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors", hasSize(2)))
                .andExpect(jsonPath("$.errors[*].field", containsInAnyOrder(
                        "head.residenceType", "head.temporaryResidence"
                )))
                .andExpect(jsonPath("$.errors[*].message", containsInAnyOrder(
                        "Trường này không dùng cho trường hợp này",
                        "Trường này không dùng cho trường hợp này"
                )));

        assertEquals(householdsBefore, countRows("household"));
        assertEquals(changesBefore, countRows("residence_change"));
        assertEquals("VACANT", apartmentStatus(apt702));
        assertEquals("PERMANENT", residentRow(h601.headId()).get("residence_type"));
    }

    @Test
    void deceasedCannotHeadNewHousehold() throws Exception {
        HouseholdFixture h601 = createOccupiedHousehold(
                "601", "Trần Văn A", LocalDate.of(2026, 1, 10), ResidenceType.PERMANENT
        );
        long deceasedId = addMember(
                h601.householdId(),
                "Trần Văn M",
                LocalDate.of(1950, 3, 3),
                RelationToHead.PARENT,
                ResidenceType.PERMANENT,
                ResidentStatus.DECEASED,
                LocalDate.of(2026, 1, 10)
        );
        residenceTestData.change(
                deceasedId,
                ResidenceChangeType.DEATH,
                h601.householdId(),
                null,
                null,
                null,
                LocalDate.of(2026, 5, 1),
                staff.getId()
        );
        long apt702 = residenceTestData.apartment("702");
        int householdsBefore = countRows("household");
        int changesBefore = countRows("residence_change");

        String body = """
                {
                  "apartmentId": %d,
                  "moveInDate": "2026-12-10",
                  "head": {
                    "residentId": %d
                  }
                }
                """.formatted(apt702, deceasedId);

        mockMvc.perform(post("/api/households")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("BUSINESS_RULE_VIOLATION"))
                .andExpect(jsonPath("$.message").value("Nhân khẩu đã mất"));

        assertEquals(householdsBefore, countRows("household"));
        assertEquals(changesBefore, countRows("residence_change"));
        assertEquals("VACANT", apartmentStatus(apt702));
        assertEquals("DECEASED", residentRow(deceasedId).get("status"));
    }

    @Test
    void formerResidentReturnsAsHead() throws Exception {
        // Old household already ended (move_out_date != null) — normal case for MOVED_OUT resident
        long apt601 = residenceTestData.apartment("601");
        long endedHouseholdId = residenceTestData.household(
                apt601, LocalDate.of(2025, 1, 1), LocalDate.of(2026, 6, 1)
        );
        long formerId = residenceTestData.resident(
                endedHouseholdId,
                "Hoàng Văn Q",
                LocalDate.of(1988, 8, 8),
                Gender.MALE,
                "001088000001",
                RelationToHead.HEAD,
                ResidenceType.PERMANENT,
                ResidentStatus.MOVED_OUT
        );
        residenceTestData.change(
                formerId,
                ResidenceChangeType.MOVE_IN,
                endedHouseholdId,
                null,
                null,
                RelationToHead.HEAD,
                LocalDate.of(2025, 1, 1),
                staff.getId()
        );
        residenceTestData.change(
                formerId,
                ResidenceChangeType.MOVE_OUT,
                endedHouseholdId,
                null,
                null,
                null,
                LocalDate.of(2026, 6, 1),
                staff.getId()
        );

        long apt702 = residenceTestData.apartment("702");
        int householdsBefore = countRows("household");
        int changesBefore = countRows("residence_change");

        // Missing residenceType -> 400
        String missingTypeBody = """
                {
                  "apartmentId": %d,
                  "moveInDate": "2026-12-10",
                  "head": {
                    "residentId": %d
                  }
                }
                """.formatted(apt702, formerId);

        mockMvc.perform(post("/api/households")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(missingTypeBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors", hasSize(1)))
                .andExpect(jsonPath("$.errors[0].field").value("head.residenceType"))
                .andExpect(jsonPath("$.errors[0].message").value("Vui lòng chọn loại cư trú"));

        assertEquals(householdsBefore, countRows("household"));
        assertEquals(changesBefore, countRows("residence_change"));
        assertEquals("VACANT", apartmentStatus(apt702));
        assertEquals("MOVED_OUT", residentRow(formerId).get("status"));

        // Valid request -> 201
        String validBody = """
                {
                  "apartmentId": %d,
                  "moveInDate": "2026-12-10",
                  "note": "Quay lại BlueMoon",
                  "head": {
                    "residentId": %d,
                    "residenceType": "PERMANENT"
                  }
                }
                """.formatted(apt702, formerId);

        MvcResult result = mockMvc.perform(post("/api/households")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.apartmentId").value(apt702))
                .andExpect(jsonPath("$.apartmentCode").value("702"))
                .andExpect(jsonPath("$.moveInDate").value("2026-12-10"))
                .andExpect(jsonPath("$.head.id").value(formerId))
                .andExpect(jsonPath("$.head.fullName").value("Hoàng Văn Q"))
                .andExpect(jsonPath("$.activeMemberCount").value(1))
                .andExpect(jsonPath("$.members", hasSize(1)))
                .andExpect(jsonPath("$.members[0].id").value(formerId))
                .andExpect(jsonPath("$.members[0].relationToHead").value("HEAD"))
                .andExpect(jsonPath("$.members[0].residenceType").value("PERMANENT"))
                .andExpect(jsonPath("$.members[0].status").value("ACTIVE"))
                .andReturn();

        long newHouseholdId = objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();

        assertEquals("OCCUPIED", apartmentStatus(apt702));
        assertEquals("VACANT", apartmentStatus(apt601));
        assertEquals(LocalDate.of(2026, 6, 1), householdMoveOutDate(endedHouseholdId));
        assertNull(householdMoveOutDate(newHouseholdId));

        Map<String, Object> residentAfter = residentRow(formerId);
        assertEquals(newHouseholdId, ((Number) residentAfter.get("household_id")).longValue());
        assertEquals("HEAD", residentAfter.get("relation_to_head"));
        assertEquals("PERMANENT", residentAfter.get("residence_type"));
        assertEquals("ACTIVE", residentAfter.get("status"));

        assertEquals(changesBefore + 1, countRows("residence_change"));
        Map<String, Object> moveInRow = jdbcTemplate.queryForMap(
                """
                        SELECT resident_id, type, household_id, from_household_id, previous_head_id,
                               relation_to_head, change_date, note, recorded_by
                        FROM residence_change
                        ORDER BY id DESC
                        LIMIT 1
                        """
        );
        assertEquals(formerId, ((Number) moveInRow.get("resident_id")).longValue());
        assertEquals("MOVE_IN", moveInRow.get("type"));
        assertEquals(newHouseholdId, ((Number) moveInRow.get("household_id")).longValue());
        assertNull(moveInRow.get("from_household_id"));
        assertNull(moveInRow.get("previous_head_id"));
        assertEquals("HEAD", moveInRow.get("relation_to_head"));
        assertEquals(LocalDate.of(2026, 12, 10), ((Date) moveInRow.get("change_date")).toLocalDate());
        assertEquals("Quay lại BlueMoon", moveInRow.get("note"));
        assertEquals(staff.getId(), ((Number) moveInRow.get("recorded_by")).longValue());
    }

    @Test
    void formerResidentRejoinsExistingHousehold() throws Exception {
        long apt601 = residenceTestData.apartment("601");
        long endedHouseholdId = residenceTestData.household(
                apt601, LocalDate.of(2025, 1, 1), LocalDate.of(2026, 5, 1)
        );
        long formerId = residenceTestData.resident(
                endedHouseholdId,
                "Đỗ Thị R",
                LocalDate.of(1995, 7, 7),
                Gender.FEMALE,
                "001095000002",
                RelationToHead.HEAD,
                ResidenceType.PERMANENT,
                ResidentStatus.MOVED_OUT
        );
        residenceTestData.change(
                formerId,
                ResidenceChangeType.MOVE_IN,
                endedHouseholdId,
                null,
                null,
                RelationToHead.HEAD,
                LocalDate.of(2025, 1, 1),
                staff.getId()
        );
        residenceTestData.change(
                formerId,
                ResidenceChangeType.MOVE_OUT,
                endedHouseholdId,
                null,
                null,
                null,
                LocalDate.of(2026, 5, 1),
                staff.getId()
        );

        HouseholdFixture target = createOccupiedHousehold(
                "702", "Vũ Văn T", LocalDate.of(2026, 3, 1), ResidenceType.PERMANENT
        );
        int residentsBefore = countRows("resident");
        int changesBefore = countRows("residence_change");

        String body = """
                {
                  "residentId": %d,
                  "relationToHead": "SPOUSE",
                  "residenceType": "PERMANENT",
                  "changeType": "MOVE_IN",
                  "changeDate": "2026-12-10",
                  "note": "Quay lại ở cùng gia đình"
                }
                """.formatted(formerId);

        mockMvc.perform(post("/api/households/{id}/residents", target.householdId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(formerId))
                .andExpect(jsonPath("$.householdId").value(target.householdId()))
                .andExpect(jsonPath("$.apartmentCode").value("702"))
                .andExpect(jsonPath("$.fullName").value("Đỗ Thị R"))
                .andExpect(jsonPath("$.relationToHead").value("SPOUSE"))
                .andExpect(jsonPath("$.residenceType").value("PERMANENT"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        assertEquals(residentsBefore, countRows("resident"));
        Map<String, Object> residentAfter = residentRow(formerId);
        assertEquals(target.householdId(), ((Number) residentAfter.get("household_id")).longValue());
        assertEquals("SPOUSE", residentAfter.get("relation_to_head"));
        assertEquals("PERMANENT", residentAfter.get("residence_type"));
        assertEquals("ACTIVE", residentAfter.get("status"));

        assertEquals(changesBefore + 1, countRows("residence_change"));
        Map<String, Object> moveInRow = jdbcTemplate.queryForMap(
                """
                        SELECT resident_id, type, household_id, from_household_id, previous_head_id,
                               relation_to_head, change_date, note, recorded_by
                        FROM residence_change
                        ORDER BY id DESC
                        LIMIT 1
                        """
        );
        assertEquals(formerId, ((Number) moveInRow.get("resident_id")).longValue());
        assertEquals("MOVE_IN", moveInRow.get("type"));
        assertEquals(target.householdId(), ((Number) moveInRow.get("household_id")).longValue());
        assertNull(moveInRow.get("from_household_id"));
        assertNull(moveInRow.get("previous_head_id"));
        assertEquals("SPOUSE", moveInRow.get("relation_to_head"));
        assertEquals(LocalDate.of(2026, 12, 10), ((Date) moveInRow.get("change_date")).toLocalDate());
        assertEquals("Quay lại ở cùng gia đình", moveInRow.get("note"));
        assertEquals(staff.getId(), ((Number) moveInRow.get("recorded_by")).longValue());
    }

    @Test
    void rejoinBeforeMoveOutDateRejected() throws Exception {
        long apt601 = residenceTestData.apartment("601");
        long endedHouseholdId = residenceTestData.household(
                apt601, LocalDate.of(2025, 1, 1), LocalDate.of(2026, 12, 10)
        );
        long formerId = residenceTestData.resident(
                endedHouseholdId,
                "Đỗ Thị R",
                LocalDate.of(1995, 7, 7),
                Gender.FEMALE,
                null,
                RelationToHead.HEAD,
                ResidenceType.PERMANENT,
                ResidentStatus.MOVED_OUT
        );
        residenceTestData.change(
                formerId,
                ResidenceChangeType.MOVE_OUT,
                endedHouseholdId,
                null,
                null,
                null,
                LocalDate.of(2026, 12, 10),
                staff.getId()
        );

        HouseholdFixture target = createOccupiedHousehold(
                "702", "Vũ Văn T", LocalDate.of(2026, 3, 1), ResidenceType.PERMANENT
        );
        int changesBefore = countRows("residence_change");

        String body = """
                {
                  "residentId": %d,
                  "relationToHead": "OTHER",
                  "residenceType": "PERMANENT",
                  "changeType": "MOVE_IN",
                  "changeDate": "2026-12-09"
                }
                """.formatted(formerId);

        mockMvc.perform(post("/api/households/{id}/residents", target.householdId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_DATE_RANGE"))
                .andExpect(jsonPath("$.message").value("Ngày không hợp lệ so với các biến đổi trước đó"));

        assertEquals(changesBefore, countRows("residence_change"));
        Map<String, Object> residentAfter = residentRow(formerId);
        assertEquals(endedHouseholdId, ((Number) residentAfter.get("household_id")).longValue());
        assertEquals("MOVED_OUT", residentAfter.get("status"));
    }

    @Test
    void addActiveResidentByIdRejected() throws Exception {
        HouseholdFixture h601 = createOccupiedHousehold(
                "601", "Trần Văn A", LocalDate.of(2026, 1, 10), ResidenceType.PERMANENT
        );
        HouseholdFixture h702 = createOccupiedHousehold(
                "702", "Vũ Văn B", LocalDate.of(2026, 1, 10), ResidenceType.PERMANENT
        );
        int changesBefore = countRows("residence_change");

        String body = """
                {
                  "residentId": %d,
                  "relationToHead": "OTHER",
                  "residenceType": "PERMANENT",
                  "changeType": "MOVE_IN",
                  "changeDate": "2026-12-10"
                }
                """.formatted(h601.headId());

        mockMvc.perform(post("/api/households/{id}/residents", h702.householdId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("BUSINESS_RULE_VIOLATION"))
                .andExpect(jsonPath("$.message").value("Nhân khẩu đang ở BlueMoon, hãy dùng chuyển hộ"));

        assertEquals(changesBefore, countRows("residence_change"));
        assertEquals(h601.householdId(), ((Number) residentRow(h601.headId()).get("household_id")).longValue());
        assertEquals("ACTIVE", residentRow(h601.headId()).get("status"));
    }

    @Test
    void birthWithResidentIdIs400() throws Exception {
        HouseholdFixture h601 = createOccupiedHousehold(
                "601", "Trần Văn A", LocalDate.of(2026, 1, 10), ResidenceType.PERMANENT
        );
        long formerId = addMember(
                h601.householdId(),
                "Trần Văn C",
                LocalDate.of(2000, 1, 1),
                RelationToHead.CHILD,
                ResidenceType.PERMANENT,
                ResidentStatus.MOVED_OUT,
                LocalDate.of(2026, 1, 10)
        );
        int changesBefore = countRows("residence_change");

        String body = """
                {
                  "residentId": %d,
                  "relationToHead": "CHILD",
                  "residenceType": "PERMANENT",
                  "changeType": "BIRTH"
                }
                """.formatted(formerId);

        mockMvc.perform(post("/api/households/{id}/residents", h601.householdId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors", hasSize(1)))
                .andExpect(jsonPath("$.errors[0].field").value("changeType"))
                .andExpect(jsonPath("$.errors[0].message").value("Loại biến đổi không hợp lệ"));

        assertEquals(changesBefore, countRows("residence_change"));
        assertEquals("MOVED_OUT", residentRow(formerId).get("status"));
    }

    @Test
    void formerResidentReturnsAsTemporaryHeadCreatesTempResidence() throws Exception {
        long apt601 = residenceTestData.apartment("601");
        long endedHouseholdId = residenceTestData.household(
                apt601, LocalDate.of(2025, 1, 1), LocalDate.of(2026, 6, 1)
        );
        long formerId = residenceTestData.resident(
                endedHouseholdId,
                "Hoàng Văn T",
                LocalDate.of(1990, 5, 5),
                Gender.MALE,
                null,
                RelationToHead.HEAD,
                ResidenceType.PERMANENT,
                ResidentStatus.MOVED_OUT
        );
        residenceTestData.change(
                formerId,
                ResidenceChangeType.MOVE_OUT,
                endedHouseholdId,
                null,
                null,
                null,
                LocalDate.of(2026, 6, 1),
                staff.getId()
        );
        long apt702 = residenceTestData.apartment("702");

        String body = """
                {
                  "apartmentId": %d,
                  "moveInDate": "2026-12-10",
                  "head": {
                    "residentId": %d,
                    "residenceType": "TEMPORARY",
                    "temporaryResidence": {
                      "fromDate": null,
                      "toDate": "2027-06-30",
                      "reason": "Thuê lại căn hộ"
                    }
                  }
                }
                """.formatted(apt702, formerId);

        mockMvc.perform(post("/api/households")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.members[0].residenceType").value("TEMPORARY"))
                .andExpect(jsonPath("$.members[0].status").value("ACTIVE"));

        assertEquals(1, countRows("temp_residence"));
        Map<String, Object> tempRow = jdbcTemplate.queryForMap(
                "SELECT resident_id, from_date, to_date, reason FROM temp_residence"
        );
        assertEquals(formerId, ((Number) tempRow.get("resident_id")).longValue());
        assertEquals(LocalDate.of(2026, 12, 10), ((Date) tempRow.get("from_date")).toLocalDate());
        assertEquals(LocalDate.of(2027, 6, 30), ((Date) tempRow.get("to_date")).toLocalDate());
        assertEquals("Thuê lại căn hộ", tempRow.get("reason"));
    }

    @Test
    void formerResidentReturnsAsHeadWithNewHeadIs400() throws Exception {
        long apt601 = residenceTestData.apartment("601");
        long endedHouseholdId = residenceTestData.household(
                apt601, LocalDate.of(2025, 1, 1), LocalDate.of(2026, 6, 1)
        );
        long formerId = residenceTestData.resident(
                endedHouseholdId,
                "Hoàng Văn Q",
                LocalDate.of(1988, 8, 8),
                Gender.MALE,
                null,
                RelationToHead.HEAD,
                ResidenceType.PERMANENT,
                ResidentStatus.MOVED_OUT
        );
        long apt702 = residenceTestData.apartment("702");
        int householdsBefore = countRows("household");

        String body = """
                {
                  "apartmentId": %d,
                  "moveInDate": "2026-12-10",
                  "head": {
                    "residentId": %d,
                    "residenceType": "PERMANENT",
                    "newHead": {
                      "residentId": 999,
                      "relations": []
                    }
                  }
                }
                """.formatted(apt702, formerId);

        mockMvc.perform(post("/api/households")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors", hasSize(1)))
                .andExpect(jsonPath("$.errors[0].field").value("head.newHead"))
                .andExpect(jsonPath("$.errors[0].message").value("Trường này không dùng cho trường hợp này"));

        assertEquals(householdsBefore, countRows("household"));
        assertEquals("VACANT", apartmentStatus(apt702));
        assertEquals("MOVED_OUT", residentRow(formerId).get("status"));
    }

    @Test
    void activeHeadMovingWithoutNewHeadRejected() throws Exception {
        HouseholdFixture h601 = createOccupiedHousehold(
                "601", "Trần Văn A", LocalDate.of(2026, 1, 10), ResidenceType.PERMANENT
        );
        addMember(
                h601.householdId(),
                "Lê Thị W",
                LocalDate.of(1983, 4, 20),
                RelationToHead.SPOUSE,
                ResidenceType.PERMANENT,
                ResidentStatus.ACTIVE,
                LocalDate.of(2026, 1, 10)
        );
        long apt702 = residenceTestData.apartment("702");
        int householdsBefore = countRows("household");
        int changesBefore = countRows("residence_change");

        String body = """
                {
                  "apartmentId": %d,
                  "moveInDate": "2026-12-10",
                  "head": {
                    "residentId": %d
                  }
                }
                """.formatted(apt702, h601.headId());

        mockMvc.perform(post("/api/households")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("NEW_HEAD_REQUIRED"))
                .andExpect(jsonPath("$.message").value("Hộ còn nhân khẩu, hãy chọn chủ hộ mới"));

        assertEquals(householdsBefore, countRows("household"));
        assertEquals(changesBefore, countRows("residence_change"));
        assertEquals("VACANT", apartmentStatus(apt702));
        assertEquals(h601.householdId(), ((Number) residentRow(h601.headId()).get("household_id")).longValue());
    }

    @Test
    void activeNonHeadWithNewHeadIs400() throws Exception {
        HouseholdFixture h601 = createOccupiedHousehold(
                "601", "Trần Văn A", LocalDate.of(2026, 1, 10), ResidenceType.PERMANENT
        );
        long childId = addMember(
                h601.householdId(),
                "Trần Văn C",
                LocalDate.of(2000, 1, 1),
                RelationToHead.CHILD,
                ResidenceType.PERMANENT,
                ResidentStatus.ACTIVE,
                LocalDate.of(2026, 1, 10)
        );
        long apt702 = residenceTestData.apartment("702");
        int householdsBefore = countRows("household");

        String body = """
                {
                  "apartmentId": %d,
                  "moveInDate": "2026-12-10",
                  "head": {
                    "residentId": %d,
                    "newHead": {
                      "residentId": %d,
                      "relations": []
                    }
                  }
                }
                """.formatted(apt702, childId, h601.headId());

        mockMvc.perform(post("/api/households")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors", hasSize(1)))
                .andExpect(jsonPath("$.errors[0].field").value("head.newHead"))
                .andExpect(jsonPath("$.errors[0].message").value("Trường này không dùng cho trường hợp này"));

        assertEquals(householdsBefore, countRows("household"));
        assertEquals("VACANT", apartmentStatus(apt702));
    }

    @Test
    void unknownResidentAsHeadIs404() throws Exception {
        long apt702 = residenceTestData.apartment("702");
        int householdsBefore = countRows("household");

        String body = """
                {
                  "apartmentId": %d,
                  "moveInDate": "2026-12-10",
                  "head": {
                    "residentId": 999999
                  }
                }
                """.formatted(apt702);

        mockMvc.perform(post("/api/households")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Không tìm thấy nhân khẩu"));

        assertEquals(householdsBefore, countRows("household"));
        assertEquals("VACANT", apartmentStatus(apt702));
    }

    @Test
    void addDeceasedResidentByIdRejected() throws Exception {
        HouseholdFixture h601 = createOccupiedHousehold(
                "601", "Trần Văn A", LocalDate.of(2026, 1, 10), ResidenceType.PERMANENT
        );
        long deceasedId = addMember(
                h601.householdId(),
                "Trần Văn M",
                LocalDate.of(1950, 3, 3),
                RelationToHead.PARENT,
                ResidenceType.PERMANENT,
                ResidentStatus.DECEASED,
                LocalDate.of(2026, 1, 10)
        );
        int changesBefore = countRows("residence_change");

        String body = """
                {
                  "residentId": %d,
                  "relationToHead": "OTHER",
                  "residenceType": "PERMANENT",
                  "changeType": "MOVE_IN",
                  "changeDate": "2026-12-10"
                }
                """.formatted(deceasedId);

        mockMvc.perform(post("/api/households/{id}/residents", h601.householdId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("BUSINESS_RULE_VIOLATION"))
                .andExpect(jsonPath("$.message").value("Nhân khẩu đã mất"));

        assertEquals(changesBefore, countRows("residence_change"));
        assertEquals("DECEASED", residentRow(deceasedId).get("status"));
    }

    @Test
    void addExistingResidentWithPersonFieldsIs400() throws Exception {
        HouseholdFixture h601 = createOccupiedHousehold(
                "601", "Trần Văn A", LocalDate.of(2026, 1, 10), ResidenceType.PERMANENT
        );
        long formerId = addMember(
                h601.householdId(),
                "Trần Văn C",
                LocalDate.of(2000, 1, 1),
                RelationToHead.CHILD,
                ResidenceType.PERMANENT,
                ResidentStatus.MOVED_OUT,
                LocalDate.of(2026, 1, 10)
        );
        int changesBefore = countRows("residence_change");

        String body = """
                {
                  "residentId": %d,
                  "fullName": "Tên thừa",
                  "dateOfBirth": "2000-01-01",
                  "gender": "MALE",
                  "idNumber": "001200000001",
                  "relationToHead": "CHILD",
                  "residenceType": "PERMANENT",
                  "changeType": "MOVE_IN",
                  "changeDate": "2026-12-10"
                }
                """.formatted(formerId);

        mockMvc.perform(post("/api/households/{id}/residents", h601.householdId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors", hasSize(4)))
                .andExpect(jsonPath("$.errors[*].field", containsInAnyOrder(
                        "fullName", "dateOfBirth", "gender", "idNumber"
                )))
                .andExpect(jsonPath("$.errors[*].message", containsInAnyOrder(
                        "Trường này không dùng cho trường hợp này",
                        "Trường này không dùng cho trường hợp này",
                        "Trường này không dùng cho trường hợp này",
                        "Trường này không dùng cho trường hợp này"
                )));

        assertEquals(changesBefore, countRows("residence_change"));
        assertEquals("MOVED_OUT", residentRow(formerId).get("status"));
    }

    @Test
    void addExistingResidentTemporaryCreatesTempResidence() throws Exception {
        long apt601 = residenceTestData.apartment("601");
        long endedHouseholdId = residenceTestData.household(
                apt601, LocalDate.of(2025, 1, 1), LocalDate.of(2026, 5, 1)
        );
        long formerId = residenceTestData.resident(
                endedHouseholdId,
                "Đỗ Thị R",
                LocalDate.of(1995, 7, 7),
                Gender.FEMALE,
                null,
                RelationToHead.HEAD,
                ResidenceType.PERMANENT,
                ResidentStatus.MOVED_OUT
        );
        residenceTestData.change(
                formerId,
                ResidenceChangeType.MOVE_OUT,
                endedHouseholdId,
                null,
                null,
                null,
                LocalDate.of(2026, 5, 1),
                staff.getId()
        );
        HouseholdFixture target = createOccupiedHousehold(
                "702", "Vũ Văn T", LocalDate.of(2026, 3, 1), ResidenceType.PERMANENT
        );

        String body = """
                {
                  "residentId": %d,
                  "relationToHead": "OTHER",
                  "residenceType": "TEMPORARY",
                  "changeType": "MOVE_IN",
                  "changeDate": "2026-12-10",
                  "temporaryResidence": {
                    "fromDate": null,
                    "toDate": "2027-03-31",
                    "reason": "Ở nhờ"
                  }
                }
                """.formatted(formerId);

        mockMvc.perform(post("/api/households/{id}/residents", target.householdId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(formerId))
                .andExpect(jsonPath("$.residenceType").value("TEMPORARY"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        assertEquals(1, countRows("temp_residence"));
        Map<String, Object> tempRow = jdbcTemplate.queryForMap(
                "SELECT resident_id, from_date, to_date, reason FROM temp_residence"
        );
        assertEquals(formerId, ((Number) tempRow.get("resident_id")).longValue());
        assertEquals(LocalDate.of(2026, 12, 10), ((Date) tempRow.get("from_date")).toLocalDate());
        assertEquals(LocalDate.of(2027, 3, 31), ((Date) tempRow.get("to_date")).toLocalDate());
        assertEquals("Ở nhờ", tempRow.get("reason"));
    }

    @Test
    void addExistingResidentAsHeadRejected() throws Exception {
        HouseholdFixture target = createOccupiedHousehold(
                "702", "Vũ Văn T", LocalDate.of(2026, 3, 1), ResidenceType.PERMANENT
        );
        long formerId = addMember(
                target.householdId(),
                "Đỗ Thị R",
                LocalDate.of(1995, 7, 7),
                RelationToHead.CHILD,
                ResidenceType.PERMANENT,
                ResidentStatus.MOVED_OUT,
                LocalDate.of(2026, 3, 1)
        );
        int changesBefore = countRows("residence_change");

        String body = """
                {
                  "residentId": %d,
                  "relationToHead": "HEAD",
                  "residenceType": "PERMANENT",
                  "changeType": "MOVE_IN",
                  "changeDate": "2026-12-10"
                }
                """.formatted(formerId);

        mockMvc.perform(post("/api/households/{id}/residents", target.householdId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_RELATIONS"))
                .andExpect(jsonPath("$.message").value("Đổi chủ hộ phải dùng thao tác đổi chủ hộ"));

        assertEquals(changesBefore, countRows("residence_change"));
        assertEquals("MOVED_OUT", residentRow(formerId).get("status"));
    }

    @Test
    void addExistingResidentToEndedHouseholdRejected() throws Exception {
        long apt601 = residenceTestData.apartment("601");
        long endedHouseholdId = residenceTestData.household(
                apt601, LocalDate.of(2025, 1, 1), LocalDate.of(2026, 5, 1)
        );
        long formerId = residenceTestData.resident(
                endedHouseholdId,
                "Đỗ Thị R",
                LocalDate.of(1995, 7, 7),
                Gender.FEMALE,
                null,
                RelationToHead.HEAD,
                ResidenceType.PERMANENT,
                ResidentStatus.MOVED_OUT
        );
        int changesBefore = countRows("residence_change");

        String body = """
                {
                  "residentId": %d,
                  "relationToHead": "CHILD",
                  "residenceType": "PERMANENT",
                  "changeType": "MOVE_IN",
                  "changeDate": "2026-12-10"
                }
                """.formatted(formerId);

        mockMvc.perform(post("/api/households/{id}/residents", endedHouseholdId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("HOUSEHOLD_ENDED"))
                .andExpect(jsonPath("$.message").value("Hộ đã chuyển đi, không thể thay đổi"));

        assertEquals(changesBefore, countRows("residence_change"));
        assertEquals("MOVED_OUT", residentRow(formerId).get("status"));
    }

    @Test
    void lastHeadMovingWithNewHeadIs400() throws Exception {
        HouseholdFixture h601 = createOccupiedHousehold(
                "601", "Phạm Văn A", LocalDate.of(2026, 2, 1), ResidenceType.PERMANENT
        );
        long apt702 = residenceTestData.apartment("702");
        int householdsBefore = countRows("household");
        int changesBefore = countRows("residence_change");

        String body = """
                {
                  "apartmentId": %d,
                  "moveInDate": "2026-12-10",
                  "head": {
                    "residentId": %d,
                    "newHead": {
                      "residentId": 999,
                      "relations": []
                    }
                  }
                }
                """.formatted(apt702, h601.headId());

        mockMvc.perform(post("/api/households")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors", hasSize(1)))
                .andExpect(jsonPath("$.errors[0].field").value("head.newHead"))
                .andExpect(jsonPath("$.errors[0].message").value("Trường này không dùng cho trường hợp này"));

        assertEquals(householdsBefore, countRows("household"));
        assertEquals(changesBefore, countRows("residence_change"));
        assertEquals("VACANT", apartmentStatus(apt702));
        assertEquals("OCCUPIED", apartmentStatus(h601.apartmentId()));
        assertNull(householdMoveOutDate(h601.householdId()));
    }

    @Test
    void formerResidentReturnsAsHeadBeforeMoveOutDateRejected() throws Exception {
        long apt601 = residenceTestData.apartment("601");
        long endedHouseholdId = residenceTestData.household(
                apt601, LocalDate.of(2025, 1, 1), LocalDate.of(2026, 12, 10)
        );
        long formerId = residenceTestData.resident(
                endedHouseholdId,
                "Hoàng Văn Q",
                LocalDate.of(1988, 8, 8),
                Gender.MALE,
                null,
                RelationToHead.HEAD,
                ResidenceType.PERMANENT,
                ResidentStatus.MOVED_OUT
        );
        residenceTestData.change(
                formerId,
                ResidenceChangeType.MOVE_OUT,
                endedHouseholdId,
                null,
                null,
                null,
                LocalDate.of(2026, 12, 10),
                staff.getId()
        );
        long apt702 = residenceTestData.apartment("702");
        int householdsBefore = countRows("household");
        int changesBefore = countRows("residence_change");

        String body = """
                {
                  "apartmentId": %d,
                  "moveInDate": "2026-12-09",
                  "head": {
                    "residentId": %d,
                    "residenceType": "PERMANENT"
                  }
                }
                """.formatted(apt702, formerId);

        mockMvc.perform(post("/api/households")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_DATE_RANGE"))
                .andExpect(jsonPath("$.message").value("Ngày không hợp lệ so với các biến đổi trước đó"));

        assertEquals(householdsBefore, countRows("household"));
        assertEquals(changesBefore, countRows("residence_change"));
        assertEquals("VACANT", apartmentStatus(apt702));
        assertEquals("MOVED_OUT", residentRow(formerId).get("status"));
    }

    @Test
    void formerResidentRejoinsSameHousehold() throws Exception {
        HouseholdFixture h601 = createOccupiedHousehold(
                "601", "Trần Văn A", LocalDate.of(2026, 1, 10), ResidenceType.PERMANENT
        );
        long childId = addMember(
                h601.householdId(),
                "Trần Văn C",
                LocalDate.of(2000, 1, 1),
                RelationToHead.CHILD,
                ResidenceType.PERMANENT,
                ResidentStatus.MOVED_OUT,
                LocalDate.of(2026, 1, 10)
        );
        residenceTestData.change(
                childId,
                ResidenceChangeType.MOVE_OUT,
                h601.householdId(),
                null,
                null,
                null,
                LocalDate.of(2026, 6, 1),
                staff.getId()
        );
        int changesBefore = countRows("residence_change");

        String body = """
                {
                  "residentId": %d,
                  "relationToHead": "CHILD",
                  "residenceType": "PERMANENT",
                  "changeType": "MOVE_IN",
                  "changeDate": "2026-12-10"
                }
                """.formatted(childId);

        mockMvc.perform(post("/api/households/{id}/residents", h601.householdId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(childId))
                .andExpect(jsonPath("$.householdId").value(h601.householdId()))
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        assertEquals(changesBefore + 1, countRows("residence_change"));
        assertEquals("ACTIVE", residentRow(childId).get("status"));
    }

    @Test
    void addUnknownResidentByIdIs404() throws Exception {
        HouseholdFixture h601 = createOccupiedHousehold(
                "601", "Trần Văn A", LocalDate.of(2026, 1, 10), ResidenceType.PERMANENT
        );
        int changesBefore = countRows("residence_change");

        String body = """
                {
                  "residentId": 999999,
                  "relationToHead": "CHILD",
                  "residenceType": "PERMANENT",
                  "changeType": "MOVE_IN",
                  "changeDate": "2026-12-10"
                }
                """;

        mockMvc.perform(post("/api/households/{id}/residents", h601.householdId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Không tìm thấy nhân khẩu"));

        assertEquals(changesBefore, countRows("residence_change"));
    }

    @Test
    void activeResidentHeadMoveInBeforeLatestChangeRejected() throws Exception {
        HouseholdFixture h601 = createOccupiedHousehold(
                "601", "Trần Văn A", LocalDate.of(2026, 1, 10), ResidenceType.PERMANENT
        );
        long childId = addMember(
                h601.householdId(),
                "Trần Văn C",
                LocalDate.of(2000, 1, 1),
                RelationToHead.CHILD,
                ResidenceType.PERMANENT,
                ResidentStatus.ACTIVE,
                LocalDate.of(2026, 12, 10)
        );
        long apt702 = residenceTestData.apartment("702");
        int householdsBefore = countRows("household");
        int changesBefore = countRows("residence_change");

        String body = """
                {
                  "apartmentId": %d,
                  "moveInDate": "2026-12-09",
                  "head": {
                    "residentId": %d
                  }
                }
                """.formatted(apt702, childId);

        mockMvc.perform(post("/api/households")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_DATE_RANGE"))
                .andExpect(jsonPath("$.message").value("Ngày không hợp lệ so với các biến đổi trước đó"));

        assertEquals(householdsBefore, countRows("household"));
        assertEquals(changesBefore, countRows("residence_change"));
        assertEquals("VACANT", apartmentStatus(apt702));
        Map<String, Object> unchangedChild = residentRow(childId);
        assertEquals(h601.householdId(), ((Number) unchangedChild.get("household_id")).longValue());
        assertEquals("CHILD", unchangedChild.get("relation_to_head"));
        assertEquals("ACTIVE", unchangedChild.get("status"));
    }

    @Test
    void existingResidentHeadsHouseholdBeforePreviousMoveOutRejected() throws Exception {
        HouseholdFixture h601 = createOccupiedHousehold(
                "601", "Trần Văn A", LocalDate.of(2026, 1, 10), ResidenceType.PERMANENT
        );
        long childId = addMember(
                h601.householdId(),
                "Trần Văn C",
                LocalDate.of(2000, 1, 1),
                RelationToHead.CHILD,
                ResidenceType.PERMANENT,
                ResidentStatus.ACTIVE,
                LocalDate.of(2026, 1, 10)
        );
        long apt702 = residenceTestData.apartment("702");
        residenceTestData.household(apt702, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 5));

        int householdsBefore = countRows("household");
        int changesBefore = countRows("residence_change");

        String body = """
                {
                  "apartmentId": %d,
                  "moveInDate": "2026-12-04",
                  "head": {
                    "residentId": %d
                  }
                }
                """.formatted(apt702, childId);

        mockMvc.perform(post("/api/households")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_DATE_RANGE"))
                .andExpect(jsonPath("$.message").value("Ngày không hợp lệ so với các biến đổi trước đó"));

        assertEquals(householdsBefore, countRows("household"));
        assertEquals(changesBefore, countRows("residence_change"));
        assertEquals("VACANT", apartmentStatus(apt702));
        assertEquals("OCCUPIED", apartmentStatus(h601.apartmentId()));
        assertNull(householdMoveOutDate(h601.householdId()));
        Map<String, Object> unchangedChild = residentRow(childId);
        assertEquals(h601.householdId(), ((Number) unchangedChild.get("household_id")).longValue());
        assertEquals("CHILD", unchangedChild.get("relation_to_head"));
        assertEquals("ACTIVE", unchangedChild.get("status"));
    }

    @Test
    void movedOutResidentHeadsHouseholdBeforePreviousMoveOutRejected() throws Exception {
        long apt601 = residenceTestData.apartment("601");
        long endedHousehold601 = residenceTestData.household(
                apt601, LocalDate.of(2025, 1, 1), LocalDate.of(2026, 6, 1)
        );
        long formerId = residenceTestData.resident(
                endedHousehold601,
                "Hoàng Văn Q",
                LocalDate.of(1988, 8, 8),
                Gender.MALE,
                "001088000099",
                RelationToHead.HEAD,
                ResidenceType.PERMANENT,
                ResidentStatus.MOVED_OUT
        );
        residenceTestData.change(
                formerId,
                ResidenceChangeType.MOVE_IN,
                endedHousehold601,
                null,
                null,
                RelationToHead.HEAD,
                LocalDate.of(2025, 1, 1),
                staff.getId()
        );
        residenceTestData.change(
                formerId,
                ResidenceChangeType.MOVE_OUT,
                endedHousehold601,
                null,
                null,
                null,
                LocalDate.of(2026, 6, 1),
                staff.getId()
        );

        long apt702 = residenceTestData.apartment("702");
        residenceTestData.household(apt702, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 5));

        int householdsBefore = countRows("household");
        int changesBefore = countRows("residence_change");

        String body = """
                {
                  "apartmentId": %d,
                  "moveInDate": "2026-12-04",
                  "head": {
                    "residentId": %d,
                    "residenceType": "PERMANENT"
                  }
                }
                """.formatted(apt702, formerId);

        mockMvc.perform(post("/api/households")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_DATE_RANGE"))
                .andExpect(jsonPath("$.message").value("Ngày không hợp lệ so với các biến đổi trước đó"));

        assertEquals(householdsBefore, countRows("household"));
        assertEquals(changesBefore, countRows("residence_change"));
        assertEquals("VACANT", apartmentStatus(apt702));
        assertEquals(LocalDate.of(2026, 6, 1), householdMoveOutDate(endedHousehold601));
        Map<String, Object> unchangedFormer = residentRow(formerId);
        assertEquals(endedHousehold601, ((Number) unchangedFormer.get("household_id")).longValue());
        assertEquals("MOVED_OUT", unchangedFormer.get("status"));
    }

    @Test
    void reactivatedTemporaryResidentOverlappingOldTermConflicts() throws Exception {
        long apt601 = residenceTestData.apartment("601");
        long endedHousehold601 = residenceTestData.household(
                apt601, LocalDate.of(2025, 1, 1), LocalDate.of(2026, 6, 1)
        );
        long formerId = residenceTestData.resident(
                endedHousehold601,
                "Nguyễn Thị Tạm Trú",
                LocalDate.of(1992, 4, 15),
                Gender.FEMALE,
                "001092000099",
                RelationToHead.HEAD,
                ResidenceType.TEMPORARY,
                ResidentStatus.MOVED_OUT
        );
        residenceTestData.change(
                formerId,
                ResidenceChangeType.MOVE_IN,
                endedHousehold601,
                null,
                null,
                RelationToHead.HEAD,
                LocalDate.of(2025, 1, 1),
                staff.getId()
        );
        residenceTestData.change(
                formerId,
                ResidenceChangeType.MOVE_OUT,
                endedHousehold601,
                null,
                null,
                null,
                LocalDate.of(2026, 6, 1),
                staff.getId()
        );
        residenceTestData.tempResidence(
                formerId, LocalDate.of(2025, 1, 1), LocalDate.of(2026, 12, 31)
        );

        HouseholdFixture target = createOccupiedHousehold(
                "702", "Trần Văn Đích", LocalDate.of(2026, 1, 1), ResidenceType.PERMANENT
        );
        long vacantApt703 = residenceTestData.apartment("703");

        int householdsBefore = countRows("household");
        int changesBefore = countRows("residence_change");
        int tempResidencesBefore = countRows("temp_residence");

        // Path 1: POST /api/households/{id}/residents with overlapping temporaryResidence
        String rejoinBody = """
                {
                  "residentId": %d,
                  "relationToHead": "SPOUSE",
                  "residenceType": "TEMPORARY",
                  "changeType": "MOVE_IN",
                  "changeDate": "2026-12-10",
                  "temporaryResidence": {
                    "toDate": "2027-06-30",
                    "reason": "Quay lại thuê"
                  }
                }
                """.formatted(formerId);

        mockMvc.perform(post("/api/households/{id}/residents", target.householdId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(rejoinBody))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"))
                .andExpect(jsonPath("$.message").value("Thời gian tạm trú trùng với lần đăng ký khác"));

        assertEquals(householdsBefore, countRows("household"));
        assertEquals(changesBefore, countRows("residence_change"));
        assertEquals(tempResidencesBefore, countRows("temp_residence"));
        Map<String, Object> formerAfterPath1 = residentRow(formerId);
        assertEquals(endedHousehold601, ((Number) formerAfterPath1.get("household_id")).longValue());
        assertEquals("MOVED_OUT", formerAfterPath1.get("status"));

        // Path 2: POST /api/households with boundary-day overlapping temporaryResidence
        String newHouseholdBody = """
                {
                  "apartmentId": %d,
                  "moveInDate": "2026-12-10",
                  "head": {
                    "residentId": %d,
                    "residenceType": "TEMPORARY",
                    "temporaryResidence": {
                      "fromDate": "2026-12-31",
                      "toDate": "2027-06-30",
                      "reason": "Thuê căn mới"
                    }
                  }
                }
                """.formatted(vacantApt703, formerId);

        mockMvc.perform(post("/api/households")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(newHouseholdBody))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"))
                .andExpect(jsonPath("$.message").value("Thời gian tạm trú trùng với lần đăng ký khác"));

        assertEquals(householdsBefore, countRows("household"));
        assertEquals(changesBefore, countRows("residence_change"));
        assertEquals(tempResidencesBefore, countRows("temp_residence"));
        assertEquals("VACANT", apartmentStatus(vacantApt703));
        Map<String, Object> formerAfterPath2 = residentRow(formerId);
        assertEquals(endedHousehold601, ((Number) formerAfterPath2.get("household_id")).longValue());
        assertEquals("MOVED_OUT", formerAfterPath2.get("status"));
    }
}
