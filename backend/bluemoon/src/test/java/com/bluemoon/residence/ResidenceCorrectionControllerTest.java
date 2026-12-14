package com.bluemoon.residence;

import com.bluemoon.identity.entity.AccountStatus;
import com.bluemoon.identity.entity.Role;
import com.bluemoon.identity.entity.UserAccount;
import com.bluemoon.identity.repository.UserAccountRepository;
import com.bluemoon.residence.entity.Gender;
import com.bluemoon.residence.entity.RelationToHead;
import com.bluemoon.residence.entity.ResidenceChangeType;
import com.bluemoon.residence.entity.ResidenceType;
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
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ResidenceCorrectionControllerTest {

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

    @Autowired
    private Clock clock;

    private UserAccount staff;
    private UserAccount admin;
    private UserAccount accountant;
    private String staffToken;
    private String adminToken;
    private String accountantToken;

    @BeforeEach
    void setUp() {
        residenceTestData.clean();
        userAccountRepository.deleteAll();
        staff = testUsers.create("staff_corr", Role.STAFF, AccountStatus.ACTIVE, false);
        admin = testUsers.create("admin_corr", Role.ADMIN, AccountStatus.ACTIVE, false);
        accountant = testUsers.create("acc_corr", Role.ACCOUNTANT, AccountStatus.ACTIVE, false);
        staffToken = testUsers.tokenFor(staff);
        adminToken = testUsers.tokenFor(admin);
        accountantToken = testUsers.tokenFor(accountant);
    }

    @AfterEach
    void tearDown() {
        residenceTestData.clean();
    }

    private record HouseholdFixture(long apartmentId, long householdId, long headId, long foundingChangeId) {
    }

    private HouseholdFixture createHouseholdViaApi(
            String aptCode,
            LocalDate moveInDate,
            LocalDate headDob,
            String headIdNumber,
            ResidenceType residenceType,
            Map<String, Object> temporaryResidence
    ) throws Exception {
        long aptId = residenceTestData.apartment(aptCode);
        Map<String, Object> head = new LinkedHashMap<>();
        head.put("fullName", "Trần Văn A");
        head.put("dateOfBirth", headDob.toString());
        head.put("gender", "MALE");
        head.put("idNumber", headIdNumber);
        head.put("residenceType", residenceType.name());
        if (temporaryResidence != null) {
            head.put("temporaryResidence", temporaryResidence);
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("apartmentId", aptId);
        body.put("moveInDate", moveInDate.toString());
        body.put("note", "Lập hộ");
        body.put("head", head);

        MvcResult result = mockMvc.perform(post("/api/households")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        long householdId = json.get("id").asLong();
        long headId = json.get("head").get("id").asLong();
        Long foundingChangeId = jdbcTemplate.queryForObject(
                "SELECT id FROM residence_change WHERE household_id = ? ORDER BY id ASC LIMIT 1",
                Long.class,
                householdId
        );
        assertNotNull(foundingChangeId);
        return new HouseholdFixture(aptId, householdId, headId, foundingChangeId);
    }

    private long addMemberViaApi(
            long householdId,
            String fullName,
            LocalDate dob,
            String idNumber,
            RelationToHead relation,
            ResidenceChangeType changeType,
            LocalDate changeDate
    ) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("fullName", fullName);
        body.put("dateOfBirth", dob.toString());
        body.put("gender", "FEMALE");
        body.put("idNumber", idNumber);
        body.put("relationToHead", relation.name());
        body.put("residenceType", "PERMANENT");
        body.put("changeType", changeType.name());
        if (changeDate != null) {
            body.put("changeDate", changeDate.toString());
        }

        MvcResult result = mockMvc.perform(post("/api/households/{id}/residents", householdId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andReturn();

        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private Map<String, Object> residentUpdateBody(
            String fullName,
            LocalDate dob,
            Gender gender,
            String idNumber,
            RelationToHead relation
    ) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("fullName", fullName);
        body.put("dateOfBirth", dob.toString());
        body.put("gender", gender.name());
        body.put("idNumber", idNumber);
        body.put("relationToHead", relation.name());
        return body;
    }

    private Map<String, Object> changeRow(long changeId) {
        return jdbcTemplate.queryForMap(
                """
                        SELECT change_date, original_change_date, corrected_at, corrected_by
                        FROM residence_change
                        WHERE id = ?
                        """,
                changeId
        );
    }

    private LocalDate householdMoveInDate(long householdId) {
        Date date = jdbcTemplate.queryForObject(
                "SELECT move_in_date FROM household WHERE id = ?",
                Date.class,
                householdId
        );
        return date.toLocalDate();
    }

    @Test
    void correctMoveInDateUpdatesFoundingRowWithTrace() throws Exception {
        HouseholdFixture fixture = createHouseholdViaApi(
                "1201",
                LocalDate.of(2026, 12, 10),
                LocalDate.of(1985, 3, 2),
                "001085000101",
                ResidenceType.PERMANENT,
                null
        );

        mockMvc.perform(put("/api/households/{id}", fixture.householdId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("moveInDate", "2026-12-08"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(fixture.householdId()))
                .andExpect(jsonPath("$.moveInDate").value("2026-12-08"))
                .andExpect(jsonPath("$.head.id").value(fixture.headId()))
                .andExpect(jsonPath("$.activeMemberCount").value(1));

        assertEquals(LocalDate.of(2026, 12, 8), householdMoveInDate(fixture.householdId()));
        Map<String, Object> rowAfterFirst = changeRow(fixture.foundingChangeId());
        assertEquals(LocalDate.of(2026, 12, 8), ((Date) rowAfterFirst.get("change_date")).toLocalDate());
        assertEquals(LocalDate.of(2026, 12, 10), ((Date) rowAfterFirst.get("original_change_date")).toLocalDate());
        assertEquals(staff.getId(), ((Number) rowAfterFirst.get("corrected_by")).longValue());
        Timestamp firstCorrectedAt = (Timestamp) rowAfterFirst.get("corrected_at");
        assertNotNull(firstCorrectedAt);
        assertEquals(0, firstCorrectedAt.toLocalDateTime().getNano());

        // Second correction keeps original_change_date = 2026-12-10 and updates corrected_by/corrected_at
        mockMvc.perform(put("/api/households/{id}", fixture.householdId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("moveInDate", "2026-12-07"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.moveInDate").value("2026-12-07"));

        assertEquals(LocalDate.of(2026, 12, 7), householdMoveInDate(fixture.householdId()));
        Map<String, Object> rowAfterSecond = changeRow(fixture.foundingChangeId());
        assertEquals(LocalDate.of(2026, 12, 7), ((Date) rowAfterSecond.get("change_date")).toLocalDate());
        assertEquals(LocalDate.of(2026, 12, 10), ((Date) rowAfterSecond.get("original_change_date")).toLocalDate());
        assertEquals(admin.getId(), ((Number) rowAfterSecond.get("corrected_by")).longValue());
        Timestamp secondCorrectedAt = (Timestamp) rowAfterSecond.get("corrected_at");
        assertNotNull(secondCorrectedAt);
        assertEquals(0, secondCorrectedAt.toLocalDateTime().getNano());
    }

    @Test
    void sameMoveInDateWritesNoTrace() throws Exception {
        HouseholdFixture fixture = createHouseholdViaApi(
                "1202",
                LocalDate.of(2026, 12, 10),
                LocalDate.of(1985, 3, 2),
                "001085000102",
                ResidenceType.PERMANENT,
                null
        );

        mockMvc.perform(put("/api/households/{id}", fixture.householdId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("moveInDate", "2026-12-10"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.moveInDate").value("2026-12-10"));

        assertEquals(LocalDate.of(2026, 12, 10), householdMoveInDate(fixture.householdId()));
        Map<String, Object> row = changeRow(fixture.foundingChangeId());
        assertEquals(LocalDate.of(2026, 12, 10), ((Date) row.get("change_date")).toLocalDate());
        assertNull(row.get("original_change_date"));
        assertNull(row.get("corrected_at"));
        assertNull(row.get("corrected_by"));
    }

    @Test
    void moveInDateAfterEarliestOtherChangeRejected() throws Exception {
        HouseholdFixture fixture = createHouseholdViaApi(
                "1203",
                LocalDate.of(2026, 12, 10),
                LocalDate.of(1985, 3, 2),
                "001085000103",
                ResidenceType.PERMANENT,
                null
        );
        addMemberViaApi(
                fixture.householdId(),
                "Nguyễn Thị W",
                LocalDate.of(1987, 5, 5),
                "001087000103",
                RelationToHead.SPOUSE,
                ResidenceChangeType.MOVE_IN,
                LocalDate.of(2026, 12, 11)
        );
        addMemberViaApi(
                fixture.householdId(),
                "Trần Văn C",
                LocalDate.of(2010, 6, 6),
                null,
                RelationToHead.CHILD,
                ResidenceChangeType.MOVE_IN,
                LocalDate.of(2026, 12, 13)
        );

        mockMvc.perform(put("/api/households/{id}", fixture.householdId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("moveInDate", "2026-12-12"))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_DATE_RANGE"))
                .andExpect(jsonPath("$.message").value("Ngày không hợp lệ so với các biến đổi trước đó"));

        assertEquals(LocalDate.of(2026, 12, 10), householdMoveInDate(fixture.householdId()));
        Map<String, Object> unchangedRow = changeRow(fixture.foundingChangeId());
        assertEquals(LocalDate.of(2026, 12, 10), ((Date) unchangedRow.get("change_date")).toLocalDate());
        assertNull(unchangedRow.get("original_change_date"));
        assertNull(unchangedRow.get("corrected_at"));
        assertNull(unchangedRow.get("corrected_by"));

        // Boundary: equal to earliest other change (2026-12-11) is allowed
        mockMvc.perform(put("/api/households/{id}", fixture.householdId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("moveInDate", "2026-12-11"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.moveInDate").value("2026-12-11"));

        assertEquals(LocalDate.of(2026, 12, 11), householdMoveInDate(fixture.householdId()));
        Map<String, Object> updatedRow = changeRow(fixture.foundingChangeId());
        assertEquals(LocalDate.of(2026, 12, 11), ((Date) updatedRow.get("change_date")).toLocalDate());
        assertEquals(LocalDate.of(2026, 12, 10), ((Date) updatedRow.get("original_change_date")).toLocalDate());
        assertNotNull(updatedRow.get("corrected_at"));
        assertEquals(staff.getId(), ((Number) updatedRow.get("corrected_by")).longValue());
    }

    @Test
    void moveInDateBeforeFoundingHeadBirthRejected() throws Exception {
        HouseholdFixture fixture = createHouseholdViaApi(
                "1204",
                LocalDate.of(2026, 12, 10),
                LocalDate.of(1985, 3, 2),
                "001085000104",
                ResidenceType.PERMANENT,
                null
        );

        mockMvc.perform(put("/api/households/{id}", fixture.householdId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("moveInDate", "1985-03-01"))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_DATE_RANGE"))
                .andExpect(jsonPath("$.message").value("Ngày không hợp lệ so với các biến đổi trước đó"));

        assertEquals(LocalDate.of(2026, 12, 10), householdMoveInDate(fixture.householdId()));
        Map<String, Object> unchangedRow = changeRow(fixture.foundingChangeId());
        assertEquals(LocalDate.of(2026, 12, 10), ((Date) unchangedRow.get("change_date")).toLocalDate());
        assertNull(unchangedRow.get("original_change_date"));
        assertNull(unchangedRow.get("corrected_at"));
        assertNull(unchangedRow.get("corrected_by"));
    }

    @Test
    void moveInDateBeforeReactivatedFoundingHeadPriorChangeRejected() throws Exception {
        // Head founded household 1 on 2026-10-01, moved out on 2026-11-20, then returned to found household 2 on 2026-12-10
        HouseholdFixture first = createHouseholdViaApi(
                "1204A",
                LocalDate.of(2026, 10, 1),
                LocalDate.of(1985, 3, 2),
                "001085000141",
                ResidenceType.PERMANENT,
                null
        );
        mockMvc.perform(post("/api/households/{id}/move-out", first.householdId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("moveOutDate", "2026-11-20"))))
                .andExpect(status().isOk());

        long apt2 = residenceTestData.apartment("1204B");
        Map<String, Object> createBody = Map.of(
                "apartmentId", apt2,
                "moveInDate", "2026-12-10",
                "head", Map.of(
                        "residentId", first.headId(),
                        "residenceType", "PERMANENT"
                )
        );
        MvcResult createResult = mockMvc.perform(post("/api/households")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createBody)))
                .andExpect(status().isCreated())
                .andReturn();
        long secondHouseholdId = objectMapper.readTree(createResult.getResponse().getContentAsString())
                .get("id").asLong();
        Long secondFoundingId = jdbcTemplate.queryForObject(
                "SELECT id FROM residence_change WHERE household_id = ? ORDER BY id ASC LIMIT 1",
                Long.class,
                secondHouseholdId
        );
        assertNotNull(secondFoundingId);

        mockMvc.perform(put("/api/households/{id}", secondHouseholdId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("moveInDate", "2026-11-19"))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_DATE_RANGE"))
                .andExpect(jsonPath("$.message").value("Ngày không hợp lệ so với các biến đổi trước đó"));

        assertEquals(LocalDate.of(2026, 12, 10), householdMoveInDate(secondHouseholdId));
        Map<String, Object> unchangedRow = changeRow(secondFoundingId);
        assertEquals(LocalDate.of(2026, 12, 10), ((Date) unchangedRow.get("change_date")).toLocalDate());
        assertNull(unchangedRow.get("original_change_date"));
        assertNull(unchangedRow.get("corrected_at"));
        assertNull(unchangedRow.get("corrected_by"));
    }

    @Test
    void moveInDateAfterTempResidenceFromDateRejected() throws Exception {
        HouseholdFixture fixture = createHouseholdViaApi(
                "1205",
                LocalDate.of(2026, 12, 10),
                LocalDate.of(1985, 3, 2),
                "001085000105",
                ResidenceType.TEMPORARY,
                Map.of("toDate", "2027-06-30", "reason", "Thuê nhà")
        );

        mockMvc.perform(put("/api/households/{id}", fixture.householdId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("moveInDate", "2026-12-11"))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_DATE_RANGE"))
                .andExpect(jsonPath("$.message").value("Ngày không hợp lệ so với các biến đổi trước đó"));

        assertEquals(LocalDate.of(2026, 12, 10), householdMoveInDate(fixture.householdId()));
        Map<String, Object> unchangedRow = changeRow(fixture.foundingChangeId());
        assertEquals(LocalDate.of(2026, 12, 10), ((Date) unchangedRow.get("change_date")).toLocalDate());
        assertNull(unchangedRow.get("original_change_date"));
        assertNull(unchangedRow.get("corrected_at"));
        assertNull(unchangedRow.get("corrected_by"));

        // Moving moveInDate earlier is allowed and temp_residence.from_date does not follow
        mockMvc.perform(put("/api/households/{id}", fixture.householdId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("moveInDate", "2026-12-08"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.moveInDate").value("2026-12-08"));

        Date tempFromDate = jdbcTemplate.queryForObject(
                "SELECT from_date FROM temp_residence WHERE resident_id = ?",
                Date.class,
                fixture.headId()
        );
        assertEquals(LocalDate.of(2026, 12, 10), tempFromDate.toLocalDate());
    }

    @Test
    void householdFoundedByTransferCannotChangeMoveInDate() throws Exception {
        HouseholdFixture source = createHouseholdViaApi(
                "1206A",
                LocalDate.of(2026, 11, 1),
                LocalDate.of(1980, 1, 1),
                "001080000106",
                ResidenceType.PERMANENT,
                null
        );
        long childId = addMemberViaApi(
                source.householdId(),
                "Trần Văn Con",
                LocalDate.of(2000, 6, 1),
                "001200000106",
                RelationToHead.CHILD,
                ResidenceChangeType.MOVE_IN,
                LocalDate.of(2026, 11, 1)
        );

        long targetApt = residenceTestData.apartment("1206B");
        MvcResult createResult = mockMvc.perform(post("/api/households")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "apartmentId", targetApt,
                                "moveInDate", "2026-12-10",
                                "head", Map.of("residentId", childId)
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long transferHouseholdId = objectMapper.readTree(createResult.getResponse().getContentAsString())
                .get("id").asLong();
        Long foundingChangeId = jdbcTemplate.queryForObject(
                "SELECT id FROM residence_change WHERE household_id = ? ORDER BY id ASC LIMIT 1",
                Long.class,
                transferHouseholdId
        );
        assertNotNull(foundingChangeId);

        mockMvc.perform(put("/api/households/{id}", transferHouseholdId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("moveInDate", "2026-12-09"))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("BUSINESS_RULE_VIOLATION"))
                .andExpect(jsonPath("$.message").value("Hộ lập bằng chuyển hộ, không sửa được ngày chuyển đến"));

        assertEquals(LocalDate.of(2026, 12, 10), householdMoveInDate(transferHouseholdId));
        Map<String, Object> unchangedRow = changeRow(foundingChangeId);
        assertEquals(LocalDate.of(2026, 12, 10), ((Date) unchangedRow.get("change_date")).toLocalDate());
        assertNull(unchangedRow.get("original_change_date"));
        assertNull(unchangedRow.get("corrected_at"));
        assertNull(unchangedRow.get("corrected_by"));
    }

    @Test
    void sameMoveInDateOnTransferFoundedHouseholdIsNoOp() throws Exception {
        HouseholdFixture source = createHouseholdViaApi(
                "1206C",
                LocalDate.of(2026, 11, 1),
                LocalDate.of(1980, 1, 1),
                "001080000161",
                ResidenceType.PERMANENT,
                null
        );
        long childId = addMemberViaApi(
                source.householdId(),
                "Trần Văn Con Hai",
                LocalDate.of(2000, 6, 1),
                "001200000161",
                RelationToHead.CHILD,
                ResidenceChangeType.MOVE_IN,
                LocalDate.of(2026, 11, 1)
        );

        long targetApt = residenceTestData.apartment("1206D");
        MvcResult createResult = mockMvc.perform(post("/api/households")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "apartmentId", targetApt,
                                "moveInDate", "2026-12-10",
                                "head", Map.of("residentId", childId)
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long transferHouseholdId = objectMapper.readTree(createResult.getResponse().getContentAsString())
                .get("id").asLong();
        Long foundingChangeId = jdbcTemplate.queryForObject(
                "SELECT id FROM residence_change WHERE household_id = ? ORDER BY id ASC LIMIT 1",
                Long.class,
                transferHouseholdId
        );
        assertNotNull(foundingChangeId);

        mockMvc.perform(put("/api/households/{id}", transferHouseholdId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("moveInDate", "2026-12-10"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(transferHouseholdId))
                .andExpect(jsonPath("$.moveInDate").value("2026-12-10"));

        assertEquals(LocalDate.of(2026, 12, 10), householdMoveInDate(transferHouseholdId));
        Map<String, Object> unchangedRow = changeRow(foundingChangeId);
        assertEquals(LocalDate.of(2026, 12, 10), ((Date) unchangedRow.get("change_date")).toLocalDate());
        assertNull(unchangedRow.get("original_change_date"));
        assertNull(unchangedRow.get("corrected_at"));
        assertNull(unchangedRow.get("corrected_by"));
    }

    @Test
    void updateEndedHouseholdRejected() throws Exception {
        HouseholdFixture fixture = createHouseholdViaApi(
                "1207",
                LocalDate.of(2026, 12, 1),
                LocalDate.of(1985, 3, 2),
                "001085000107",
                ResidenceType.PERMANENT,
                null
        );
        mockMvc.perform(post("/api/households/{id}/move-out", fixture.householdId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("moveOutDate", "2026-12-10"))))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/households/{id}", fixture.householdId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("moveInDate", "2026-11-30"))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("HOUSEHOLD_ENDED"))
                .andExpect(jsonPath("$.message").value("Hộ đã chuyển đi, không thể thay đổi"));

        assertEquals(LocalDate.of(2026, 12, 1), householdMoveInDate(fixture.householdId()));
        Map<String, Object> unchangedRow = changeRow(fixture.foundingChangeId());
        assertEquals(LocalDate.of(2026, 12, 1), ((Date) unchangedRow.get("change_date")).toLocalDate());
        assertNull(unchangedRow.get("original_change_date"));
        assertNull(unchangedRow.get("corrected_at"));
        assertNull(unchangedRow.get("corrected_by"));
    }

    @Test
    void correctDateOfBirthUpdatesBirthRow() throws Exception {
        HouseholdFixture fixture = createHouseholdViaApi(
                "1208",
                LocalDate.of(2026, 12, 1),
                LocalDate.of(1985, 3, 2),
                "001085000108",
                ResidenceType.PERMANENT,
                null
        );
        long babyId = addMemberViaApi(
                fixture.householdId(),
                "Trần Bé B",
                LocalDate.of(2026, 12, 5),
                null,
                RelationToHead.CHILD,
                ResidenceChangeType.BIRTH,
                null
        );
        Long birthChangeId = jdbcTemplate.queryForObject(
                "SELECT id FROM residence_change WHERE resident_id = ? AND type = 'BIRTH'",
                Long.class,
                babyId
        );
        assertNotNull(birthChangeId);

        mockMvc.perform(put("/api/residents/{id}", babyId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(residentUpdateBody(
                                "Trần Bé B",
                                LocalDate.of(2026, 12, 3),
                                Gender.FEMALE,
                                null,
                                RelationToHead.CHILD
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(babyId))
                .andExpect(jsonPath("$.dateOfBirth").value("2026-12-03"));

        Date storedDob = jdbcTemplate.queryForObject(
                "SELECT date_of_birth FROM resident WHERE id = ?",
                Date.class,
                babyId
        );
        assertEquals(LocalDate.of(2026, 12, 3), storedDob.toLocalDate());

        Map<String, Object> rowAfterFirst = changeRow(birthChangeId);
        assertEquals(LocalDate.of(2026, 12, 3), ((Date) rowAfterFirst.get("change_date")).toLocalDate());
        assertEquals(LocalDate.of(2026, 12, 5), ((Date) rowAfterFirst.get("original_change_date")).toLocalDate());
        assertEquals(staff.getId(), ((Number) rowAfterFirst.get("corrected_by")).longValue());
        Timestamp firstCorrectedAt = (Timestamp) rowAfterFirst.get("corrected_at");
        assertNotNull(firstCorrectedAt);
        assertEquals(0, firstCorrectedAt.toLocalDateTime().getNano());

        // Second correction keeps original_change_date = 2026-12-05
        mockMvc.perform(put("/api/residents/{id}", babyId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(residentUpdateBody(
                                "Trần Bé B",
                                LocalDate.of(2026, 12, 4),
                                Gender.FEMALE,
                                null,
                                RelationToHead.CHILD
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dateOfBirth").value("2026-12-04"));

        Map<String, Object> rowAfterSecond = changeRow(birthChangeId);
        assertEquals(LocalDate.of(2026, 12, 4), ((Date) rowAfterSecond.get("change_date")).toLocalDate());
        assertEquals(LocalDate.of(2026, 12, 5), ((Date) rowAfterSecond.get("original_change_date")).toLocalDate());
        assertEquals(admin.getId(), ((Number) rowAfterSecond.get("corrected_by")).longValue());
    }

    @Test
    void birthDobBeforeBirthHouseholdMoveInRejected() throws Exception {
        HouseholdFixture fixture = createHouseholdViaApi(
                "1208B",
                LocalDate.of(2026, 12, 1),
                LocalDate.of(1985, 3, 2),
                "001085000182",
                ResidenceType.PERMANENT,
                null
        );
        long babyId = addMemberViaApi(
                fixture.householdId(),
                "Trần Bé B2",
                LocalDate.of(2026, 12, 5),
                null,
                RelationToHead.CHILD,
                ResidenceChangeType.BIRTH,
                null
        );
        Long birthChangeId = jdbcTemplate.queryForObject(
                "SELECT id FROM residence_change WHERE resident_id = ? AND type = 'BIRTH'",
                Long.class,
                babyId
        );
        assertNotNull(birthChangeId);

        mockMvc.perform(put("/api/residents/{id}", babyId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(residentUpdateBody(
                                "Trần Bé B2",
                                LocalDate.of(2026, 11, 30),
                                Gender.FEMALE,
                                null,
                                RelationToHead.CHILD
                        ))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_DATE_RANGE"))
                .andExpect(jsonPath("$.message").value("Ngày không hợp lệ so với các biến đổi trước đó"));

        Date storedDob = jdbcTemplate.queryForObject(
                "SELECT date_of_birth FROM resident WHERE id = ?",
                Date.class,
                babyId
        );
        assertEquals(LocalDate.of(2026, 12, 5), storedDob.toLocalDate());
        Map<String, Object> unchangedRow = changeRow(birthChangeId);
        assertEquals(LocalDate.of(2026, 12, 5), ((Date) unchangedRow.get("change_date")).toLocalDate());
        assertNull(unchangedRow.get("original_change_date"));
        assertNull(unchangedRow.get("corrected_at"));
        assertNull(unchangedRow.get("corrected_by"));
    }

    @Test
    void dobAfterMoveInRejected() throws Exception {
        HouseholdFixture fixture = createHouseholdViaApi(
                "1209",
                LocalDate.of(2026, 12, 10),
                LocalDate.of(1985, 3, 2),
                "001085000109",
                ResidenceType.PERMANENT,
                null
        );
        long memberId = addMemberViaApi(
                fixture.householdId(),
                "Lê Thị M",
                LocalDate.of(1990, 5, 1),
                "001090000109",
                RelationToHead.SPOUSE,
                ResidenceChangeType.MOVE_IN,
                LocalDate.of(2026, 12, 10)
        );
        Long moveInChangeId = jdbcTemplate.queryForObject(
                "SELECT id FROM residence_change WHERE resident_id = ?",
                Long.class,
                memberId
        );
        assertNotNull(moveInChangeId);

        mockMvc.perform(put("/api/residents/{id}", memberId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(residentUpdateBody(
                                "Lê Thị M",
                                LocalDate.of(2026, 12, 11),
                                Gender.FEMALE,
                                "001090000109",
                                RelationToHead.SPOUSE
                        ))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_DATE_RANGE"))
                .andExpect(jsonPath("$.message").value("Ngày không hợp lệ so với các biến đổi trước đó"));

        Date storedDob = jdbcTemplate.queryForObject(
                "SELECT date_of_birth FROM resident WHERE id = ?",
                Date.class,
                memberId
        );
        assertEquals(LocalDate.of(1990, 5, 1), storedDob.toLocalDate());
        Map<String, Object> unchangedRow = changeRow(moveInChangeId);
        assertEquals(LocalDate.of(2026, 12, 10), ((Date) unchangedRow.get("change_date")).toLocalDate());
        assertNull(unchangedRow.get("original_change_date"));
        assertNull(unchangedRow.get("corrected_at"));
        assertNull(unchangedRow.get("corrected_by"));
    }

    @Test
    void dobOfPersonWithoutBirthRowDoesNotTouchLog() throws Exception {
        HouseholdFixture fixture = createHouseholdViaApi(
                "1210",
                LocalDate.of(2026, 12, 10),
                LocalDate.of(1985, 3, 2),
                "001085000110",
                ResidenceType.PERMANENT,
                null
        );
        long memberId = addMemberViaApi(
                fixture.householdId(),
                "Lê Thị N",
                LocalDate.of(1990, 5, 1),
                "001090000110",
                RelationToHead.SPOUSE,
                ResidenceChangeType.MOVE_IN,
                LocalDate.of(2026, 12, 10)
        );
        Long moveInChangeId = jdbcTemplate.queryForObject(
                "SELECT id FROM residence_change WHERE resident_id = ?",
                Long.class,
                memberId
        );
        assertNotNull(moveInChangeId);

        mockMvc.perform(put("/api/residents/{id}", memberId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(residentUpdateBody(
                                "Lê Thị N",
                                LocalDate.of(1990, 5, 15),
                                Gender.FEMALE,
                                "001090000110",
                                RelationToHead.SPOUSE
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dateOfBirth").value("1990-05-15"));

        Date storedDob = jdbcTemplate.queryForObject(
                "SELECT date_of_birth FROM resident WHERE id = ?",
                Date.class,
                memberId
        );
        assertEquals(LocalDate.of(1990, 5, 15), storedDob.toLocalDate());
        Map<String, Object> untouchedRow = changeRow(moveInChangeId);
        assertEquals(LocalDate.of(2026, 12, 10), ((Date) untouchedRow.get("change_date")).toLocalDate());
        assertNull(untouchedRow.get("original_change_date"));
        assertNull(untouchedRow.get("corrected_at"));
        assertNull(untouchedRow.get("corrected_by"));
    }

    @Test
    void updateResidentInfo() throws Exception {
        HouseholdFixture fixture = createHouseholdViaApi(
                "1211",
                LocalDate.of(2026, 12, 10),
                LocalDate.of(1985, 3, 2),
                "001085000111",
                ResidenceType.PERMANENT,
                null
        );
        long memberId = addMemberViaApi(
                fixture.householdId(),
                "Phạm Văn Cũ",
                LocalDate.of(1992, 4, 5),
                null,
                RelationToHead.OTHER,
                ResidenceChangeType.MOVE_IN,
                LocalDate.of(2026, 12, 10)
        );

        mockMvc.perform(put("/api/residents/{id}", memberId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(residentUpdateBody(
                                "  Phạm Văn Mới  ",
                                LocalDate.of(1992, 4, 5),
                                Gender.MALE,
                                "001092000111",
                                RelationToHead.SIBLING
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(memberId))
                .andExpect(jsonPath("$.householdId").value(fixture.householdId()))
                .andExpect(jsonPath("$.apartmentCode").value("1211"))
                .andExpect(jsonPath("$.fullName").value("Phạm Văn Mới"))
                .andExpect(jsonPath("$.dateOfBirth").value("1992-04-05"))
                .andExpect(jsonPath("$.gender").value("MALE"))
                .andExpect(jsonPath("$.idNumber").value("001092000111"))
                .andExpect(jsonPath("$.relationToHead").value("SIBLING"))
                .andExpect(jsonPath("$.residenceType").value("PERMANENT"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        Map<String, Object> dbRow = jdbcTemplate.queryForMap(
                """
                        SELECT full_name, date_of_birth, gender, id_number, relation_to_head, residence_type, status
                        FROM resident
                        WHERE id = ?
                        """,
                memberId
        );
        assertEquals("Phạm Văn Mới", dbRow.get("full_name"));
        assertEquals(LocalDate.of(1992, 4, 5), ((Date) dbRow.get("date_of_birth")).toLocalDate());
        assertEquals("MALE", dbRow.get("gender"));
        assertEquals("001092000111", dbRow.get("id_number"));
        assertEquals("SIBLING", dbRow.get("relation_to_head"));
        assertEquals("PERMANENT", dbRow.get("residence_type"));
        assertEquals("ACTIVE", dbRow.get("status"));
    }

    @Test
    void updateResidentSameIdNumberAsSelfAllowed() throws Exception {
        HouseholdFixture fixture = createHouseholdViaApi(
                "1211B",
                LocalDate.of(2026, 12, 10),
                LocalDate.of(1985, 3, 2),
                "001085000119",
                ResidenceType.PERMANENT,
                null
        );

        mockMvc.perform(put("/api/residents/{id}", fixture.headId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(residentUpdateBody(
                                "Trần Văn A Đã Sửa",
                                LocalDate.of(1985, 3, 2),
                                Gender.MALE,
                                "001085000119",
                                RelationToHead.HEAD
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Trần Văn A Đã Sửa"))
                .andExpect(jsonPath("$.idNumber").value("001085000119"))
                .andExpect(jsonPath("$.relationToHead").value("HEAD"));

        Map<String, Object> dbRow = jdbcTemplate.queryForMap(
                "SELECT full_name, id_number, relation_to_head FROM resident WHERE id = ?",
                fixture.headId()
        );
        assertEquals("Trần Văn A Đã Sửa", dbRow.get("full_name"));
        assertEquals("001085000119", dbRow.get("id_number"));
        assertEquals("HEAD", dbRow.get("relation_to_head"));
    }

    @Test
    void updateToHeadRejected() throws Exception {
        HouseholdFixture fixture = createHouseholdViaApi(
                "1212",
                LocalDate.of(2026, 12, 10),
                LocalDate.of(1985, 3, 2),
                "001085000112",
                ResidenceType.PERMANENT,
                null
        );
        long memberId = addMemberViaApi(
                fixture.householdId(),
                "Nguyễn Thị Vợ",
                LocalDate.of(1988, 7, 7),
                "001088000112",
                RelationToHead.SPOUSE,
                ResidenceChangeType.MOVE_IN,
                LocalDate.of(2026, 12, 10)
        );

        mockMvc.perform(put("/api/residents/{id}", memberId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(residentUpdateBody(
                                "Nguyễn Thị Vợ",
                                LocalDate.of(1988, 7, 7),
                                Gender.FEMALE,
                                "001088000112",
                                RelationToHead.HEAD
                        ))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_RELATIONS"))
                .andExpect(jsonPath("$.message").value("Đổi chủ hộ phải dùng thao tác đổi chủ hộ"));

        String storedRelation = jdbcTemplate.queryForObject(
                "SELECT relation_to_head FROM resident WHERE id = ?",
                String.class,
                memberId
        );
        assertEquals("SPOUSE", storedRelation);
    }

    @Test
    void updateHeadToChildRejected() throws Exception {
        HouseholdFixture fixture = createHouseholdViaApi(
                "1213",
                LocalDate.of(2026, 12, 10),
                LocalDate.of(1985, 3, 2),
                "001085000113",
                ResidenceType.PERMANENT,
                null
        );

        mockMvc.perform(put("/api/residents/{id}", fixture.headId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(residentUpdateBody(
                                "Trần Văn A",
                                LocalDate.of(1985, 3, 2),
                                Gender.MALE,
                                "001085000113",
                                RelationToHead.CHILD
                        ))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_RELATIONS"))
                .andExpect(jsonPath("$.message").value("Đổi chủ hộ phải dùng thao tác đổi chủ hộ"));

        String storedRelation = jdbcTemplate.queryForObject(
                "SELECT relation_to_head FROM resident WHERE id = ?",
                String.class,
                fixture.headId()
        );
        assertEquals("HEAD", storedRelation);
    }

    @Test
    void updateDuplicateIdNumberIs409() throws Exception {
        HouseholdFixture fixture = createHouseholdViaApi(
                "1214",
                LocalDate.of(2026, 12, 10),
                LocalDate.of(1985, 3, 2),
                "001085000114",
                ResidenceType.PERMANENT,
                null
        );
        long memberId = addMemberViaApi(
                fixture.householdId(),
                "Nguyễn Văn Khác",
                LocalDate.of(1991, 8, 8),
                "001091000114",
                RelationToHead.CHILD,
                ResidenceChangeType.MOVE_IN,
                LocalDate.of(2026, 12, 10)
        );

        mockMvc.perform(put("/api/residents/{id}", memberId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(residentUpdateBody(
                                "Nguyễn Văn Khác",
                                LocalDate.of(1991, 8, 8),
                                Gender.FEMALE,
                                "001085000114",
                                RelationToHead.CHILD
                        ))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"))
                .andExpect(jsonPath("$.message").value("CCCD đã tồn tại"));

        String storedIdNumber = jdbcTemplate.queryForObject(
                "SELECT id_number FROM resident WHERE id = ?",
                String.class,
                memberId
        );
        assertEquals("001091000114", storedIdNumber);
    }

    @Test
    void updateInactiveResidentRejected() throws Exception {
        HouseholdFixture fixture = createHouseholdViaApi(
                "1215",
                LocalDate.of(2026, 12, 1),
                LocalDate.of(1985, 3, 2),
                "001085000115",
                ResidenceType.PERMANENT,
                null
        );
        mockMvc.perform(post("/api/households/{id}/move-out", fixture.householdId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("moveOutDate", "2026-12-10"))))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/residents/{id}", fixture.headId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(residentUpdateBody(
                                "Tên Mới Không Hợp Lệ",
                                LocalDate.of(1985, 3, 2),
                                Gender.MALE,
                                "001085000115",
                                RelationToHead.HEAD
                        ))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("RESIDENT_INACTIVE"))
                .andExpect(jsonPath("$.message").value("Nhân khẩu không còn ở BlueMoon, không thể thay đổi"));

        String storedName = jdbcTemplate.queryForObject(
                "SELECT full_name FROM resident WHERE id = ?",
                String.class,
                fixture.headId()
        );
        assertEquals("Trần Văn A", storedName);
    }

    @Test
    void updateWithHouseholdIdFieldIs400() throws Exception {
        HouseholdFixture fixture = createHouseholdViaApi(
                "1216",
                LocalDate.of(2026, 12, 10),
                LocalDate.of(1985, 3, 2),
                "001085000116",
                ResidenceType.PERMANENT,
                null
        );

        Map<String, Object> body = residentUpdateBody(
                "Trần Văn A Mới",
                LocalDate.of(1985, 3, 2),
                Gender.MALE,
                "001085000116",
                RelationToHead.HEAD
        );
        body.put("householdId", 999L);

        mockMvc.perform(put("/api/residents/{id}", fixture.headId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isBadRequest());

        String storedName = jdbcTemplate.queryForObject(
                "SELECT full_name FROM resident WHERE id = ?",
                String.class,
                fixture.headId()
        );
        assertEquals("Trần Văn A", storedName);
    }

    @Test
    void changesResponseShowsCorrectionTrace() throws Exception {
        HouseholdFixture fixture = createHouseholdViaApi(
                "1217",
                LocalDate.of(2026, 12, 10),
                LocalDate.of(1985, 3, 2),
                "001085000117",
                ResidenceType.PERMANENT,
                null
        );

        mockMvc.perform(put("/api/households/{id}", fixture.householdId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("moveInDate", "2026-12-08"))))
                .andExpect(status().isOk());

        MvcResult result = mockMvc.perform(get("/api/residents/{id}/changes", fixture.headId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].type").value("MOVE_IN"))
                .andExpect(jsonPath("$[0].changeDate").value("2026-12-08"))
                .andExpect(jsonPath("$[0].originalChangeDate").value("2026-12-10"))
                .andExpect(jsonPath("$[0].correctedAt").isNotEmpty())
                .andExpect(jsonPath("$[0].correctedBy.id").value(admin.getId()))
                .andExpect(jsonPath("$[0].correctedBy.fullName").value(admin.getFullName()))
                .andExpect(jsonPath("$[0].recordedBy.id").value(staff.getId()))
                .andExpect(jsonPath("$[0].recordedBy.fullName").value(staff.getFullName()))
                .andReturn();

        JsonNode first = objectMapper.readTree(result.getResponse().getContentAsString()).get(0);
        LocalDateTime correctedAt = LocalDateTime.parse(first.get("correctedAt").asText());
        assertEquals(0, correctedAt.getNano());
    }

    @Test
    void updateMissingHouseholdAndResidentReturn404() throws Exception {
        mockMvc.perform(put("/api/households/{id}", 999999L)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("moveInDate", "2026-12-08"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Không tìm thấy hộ"));

        mockMvc.perform(put("/api/residents/{id}", 999999L)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(residentUpdateBody(
                                "Không Tồn Tại",
                                LocalDate.of(1990, 1, 1),
                                Gender.MALE,
                                null,
                                RelationToHead.CHILD
                        ))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Không tìm thấy nhân khẩu"));
    }

    @Test
    void accountantCannotUpdateHouseholdOrResident() throws Exception {
        HouseholdFixture fixture = createHouseholdViaApi(
                "1218",
                LocalDate.of(2026, 12, 10),
                LocalDate.of(1985, 3, 2),
                "001085000118",
                ResidenceType.PERMANENT,
                null
        );

        mockMvc.perform(put("/api/households/{id}", fixture.householdId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("moveInDate", "2026-12-08"))))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/residents/{id}", fixture.headId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(residentUpdateBody(
                                "Trần Văn A",
                                LocalDate.of(1985, 3, 2),
                                Gender.MALE,
                                "001085000118",
                                RelationToHead.HEAD
                        ))))
                .andExpect(status().isForbidden());
    }

    @Test
    void futureDatesOnUpdateRejectedWith400() throws Exception {
        HouseholdFixture fixture = createHouseholdViaApi(
                "1219",
                LocalDate.of(2026, 12, 10),
                LocalDate.of(1985, 3, 2),
                "001085000120",
                ResidenceType.PERMANENT,
                null
        );
        LocalDate tomorrow = LocalDate.now(clock).plusDays(1);

        mockMvc.perform(put("/api/households/{id}", fixture.householdId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("moveInDate", tomorrow.toString()))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[0].field").value("moveInDate"))
                .andExpect(jsonPath("$.errors[0].message").value("Ngày không được ở tương lai"));

        mockMvc.perform(put("/api/residents/{id}", fixture.headId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(residentUpdateBody(
                                "Trần Văn A",
                                tomorrow,
                                Gender.MALE,
                                "001085000120",
                                RelationToHead.HEAD
                        ))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[0].field").value("dateOfBirth"))
                .andExpect(jsonPath("$.errors[0].message").value("Ngày sinh không được ở tương lai"));

        assertEquals(LocalDate.of(2026, 12, 10), householdMoveInDate(fixture.householdId()));
        Map<String, Object> unchangedRow = changeRow(fixture.foundingChangeId());
        assertNull(unchangedRow.get("corrected_at"));
    }

    @Test
    void moveInDateUpdateWhenFoundingHeadLeftHouseholdStillChecksTheirBirthDate() throws Exception {
        HouseholdFixture fixture = createHouseholdViaApi(
                "1220",
                LocalDate.of(2026, 12, 10),
                LocalDate.of(1985, 3, 2),
                "001085000121",
                ResidenceType.PERMANENT,
                null
        );
        long spouseId = addMemberViaApi(
                fixture.householdId(),
                "Nguyễn Thị Kế Nhiệm",
                LocalDate.of(1986, 4, 4),
                "001086000121",
                RelationToHead.SPOUSE,
                ResidenceChangeType.MOVE_IN,
                LocalDate.of(2026, 12, 11)
        );
        // Founding head leaves, spouse succeeds
        mockMvc.perform(post("/api/residents/{id}/changes", fixture.headId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "type", "MOVE_OUT",
                                "changeDate", "2026-12-12",
                                "newHead", Map.of("residentId", spouseId, "relations", java.util.List.of())
                        ))))
                .andExpect(status().isCreated());

        // Still rejects moveInDate before founding head's birth date (1985-03-02)
        mockMvc.perform(put("/api/households/{id}", fixture.householdId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("moveInDate", "1985-03-01"))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_DATE_RANGE"));

        // Valid earlier moveInDate succeeds
        mockMvc.perform(put("/api/households/{id}", fixture.householdId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("moveInDate", "2026-12-08"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.moveInDate").value("2026-12-08"))
                .andExpect(jsonPath("$.head.id").value(spouseId));
    }

    @Test
    void moveInDateBeforePreviousHouseholdMoveOutRejected() throws Exception {
        HouseholdFixture previous = createHouseholdViaApi(
                "1221",
                LocalDate.of(2026, 10, 1),
                LocalDate.of(1980, 1, 1),
                "001080000221",
                ResidenceType.PERMANENT,
                null
        );
        mockMvc.perform(post("/api/households/{id}/move-out", previous.householdId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("moveOutDate", "2026-12-05"))))
                .andExpect(status().isOk());

        Map<String, Object> secondBody = Map.of(
                "apartmentId", previous.apartmentId(),
                "moveInDate", "2026-12-06",
                "head", Map.of(
                        "fullName", "Nguyễn Văn Mới",
                        "dateOfBirth", "1985-03-02",
                        "gender", "MALE",
                        "idNumber", "001085000221",
                        "residenceType", "PERMANENT"
                )
        );
        MvcResult createResult = mockMvc.perform(post("/api/households")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(secondBody)))
                .andExpect(status().isCreated())
                .andReturn();
        long currentHouseholdId = objectMapper.readTree(createResult.getResponse().getContentAsString())
                .get("id").asLong();
        Long currentFoundingId = jdbcTemplate.queryForObject(
                "SELECT id FROM residence_change WHERE household_id = ? ORDER BY id ASC LIMIT 1",
                Long.class,
                currentHouseholdId
        );
        assertNotNull(currentFoundingId);

        mockMvc.perform(put("/api/households/{id}", currentHouseholdId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("moveInDate", "2026-12-04"))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_DATE_RANGE"))
                .andExpect(jsonPath("$.message").value("Ngày không hợp lệ so với các biến đổi trước đó"));

        assertEquals(LocalDate.of(2026, 12, 6), householdMoveInDate(currentHouseholdId));
        Map<String, Object> unchangedRow = changeRow(currentFoundingId);
        assertEquals(LocalDate.of(2026, 12, 6), ((Date) unchangedRow.get("change_date")).toLocalDate());
        assertNull(unchangedRow.get("original_change_date"));
        assertNull(unchangedRow.get("corrected_at"));
        assertNull(unchangedRow.get("corrected_by"));

        // Boundary: equal to previous household's move_out_date (2026-12-05) is allowed
        mockMvc.perform(put("/api/households/{id}", currentHouseholdId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("moveInDate", "2026-12-05"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.moveInDate").value("2026-12-05"));

        assertEquals(LocalDate.of(2026, 12, 5), householdMoveInDate(currentHouseholdId));
        Map<String, Object> updatedRow = changeRow(currentFoundingId);
        assertEquals(LocalDate.of(2026, 12, 5), ((Date) updatedRow.get("change_date")).toLocalDate());
        assertEquals(LocalDate.of(2026, 12, 6), ((Date) updatedRow.get("original_change_date")).toLocalDate());
        assertNotNull(updatedRow.get("corrected_at"));
        assertEquals(staff.getId(), ((Number) updatedRow.get("corrected_by")).longValue());
    }
}
