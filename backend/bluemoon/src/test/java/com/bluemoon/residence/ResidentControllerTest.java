package com.bluemoon.residence;

import com.bluemoon.identity.entity.AccountStatus;
import com.bluemoon.identity.entity.Role;
import com.bluemoon.identity.entity.UserAccount;
import com.bluemoon.identity.repository.UserAccountRepository;
import com.bluemoon.residence.entity.Gender;
import com.bluemoon.residence.entity.RelationToHead;
import com.bluemoon.residence.entity.ResidenceType;
import com.bluemoon.residence.entity.ResidentStatus;
import com.bluemoon.support.ResidenceTestData;
import com.bluemoon.support.TestUsers;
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
class ResidentControllerTest {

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
        staff = testUsers.create("staff_res_add", Role.STAFF, AccountStatus.ACTIVE, false);
        staffToken = testUsers.tokenFor(staff);
    }

    @AfterEach
    void tearDown() {
        residenceTestData.clean();
    }

    private long createActiveHousehold(String aptCode, LocalDate moveInDate) {
        long aptId = residenceTestData.apartment(aptCode);
        long householdId = residenceTestData.household(aptId, moveInDate, null);
        residenceTestData.resident(
                householdId, "Chủ Hộ " + aptCode, LocalDate.of(1985, 1, 1), Gender.MALE,
                null, RelationToHead.HEAD, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );
        return householdId;
    }

    @Test
    void addBirthUsesDateOfBirthAsChangeDate() throws Exception {
        long householdId = createActiveHousehold("601", LocalDate.of(2026, 1, 1));

        String body = """
                {
                  "fullName": "Nguyễn Văn Bé",
                  "dateOfBirth": "2026-12-01",
                  "gender": "MALE",
                  "idNumber": null,
                  "relationToHead": "CHILD",
                  "residenceType": "PERMANENT",
                  "changeType": "BIRTH",
                  "changeDate": null,
                  "note": "Khai sinh",
                  "temporaryResidence": null
                }
                """;

        MvcResult result = mockMvc.perform(post("/api/households/{id}/residents", householdId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.householdId").value(householdId))
                .andExpect(jsonPath("$.apartmentCode").value("601"))
                .andExpect(jsonPath("$.fullName").value("Nguyễn Văn Bé"))
                .andExpect(jsonPath("$.dateOfBirth").value("2026-12-01"))
                .andExpect(jsonPath("$.gender").value("MALE"))
                .andExpect(jsonPath("$.idNumber").value(nullValue()))
                .andExpect(jsonPath("$.relationToHead").value("CHILD"))
                .andExpect(jsonPath("$.residenceType").value("PERMANENT"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andReturn();

        long residentId = objectMapper.readTree(result.getResponse().getContentAsString())
                .get("id").asLong();

        Map<String, Object> changeRow = jdbcTemplate.queryForMap(
                """
                        SELECT type, household_id, from_household_id, previous_head_id,
                               relation_to_head, change_date, note, recorded_by, created_at
                        FROM residence_change
                        WHERE resident_id = ?
                        """,
                residentId
        );
        assertEquals("BIRTH", changeRow.get("type"));
        assertEquals(householdId, ((Number) changeRow.get("household_id")).longValue());
        assertNull(changeRow.get("from_household_id"));
        assertNull(changeRow.get("previous_head_id"));
        assertEquals("CHILD", changeRow.get("relation_to_head"));
        assertEquals(Date.valueOf(LocalDate.of(2026, 12, 1)), changeRow.get("change_date"));
        assertEquals("Khai sinh", changeRow.get("note"));
        assertEquals(staff.getId(), ((Number) changeRow.get("recorded_by")).longValue());
        Timestamp createdAt = (Timestamp) changeRow.get("created_at");
        assertNotNull(createdAt);
        assertEquals(0, createdAt.toLocalDateTime().getNano());
    }

    @Test
    void birthWithChangeDateIs400() throws Exception {
        long householdId = createActiveHousehold("602", LocalDate.of(2026, 1, 1));

        String body = """
                {
                  "fullName": "Nguyễn Văn Bé",
                  "dateOfBirth": "2026-12-01",
                  "gender": "MALE",
                  "relationToHead": "CHILD",
                  "residenceType": "PERMANENT",
                  "changeType": "BIRTH",
                  "changeDate": "2026-12-01"
                }
                """;

        mockMvc.perform(post("/api/households/{id}/residents", householdId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors", hasSize(1)))
                .andExpect(jsonPath("$.errors[0].field").value("changeDate"))
                .andExpect(jsonPath("$.errors[0].message").value("Trường này không dùng cho trường hợp này"));
    }

    @Test
    void moveInWithoutChangeDateIs400() throws Exception {
        long householdId = createActiveHousehold("603", LocalDate.of(2026, 1, 1));

        String body = """
                {
                  "fullName": "Lê Thị Vợ",
                  "dateOfBirth": "1988-05-05",
                  "gender": "FEMALE",
                  "idNumber": "001088000603",
                  "relationToHead": "SPOUSE",
                  "residenceType": "PERMANENT",
                  "changeType": "MOVE_IN",
                  "changeDate": null
                }
                """;

        mockMvc.perform(post("/api/households/{id}/residents", householdId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors", hasSize(1)))
                .andExpect(jsonPath("$.errors[0].field").value("changeDate"))
                .andExpect(jsonPath("$.errors[0].message").value("Không được để trống"));
    }

    @Test
    void moveInBeforeDateOfBirthRejected() throws Exception {
        long householdId = createActiveHousehold("604", LocalDate.of(2026, 1, 1));

        String body = """
                {
                  "fullName": "Nguyễn Văn Con",
                  "dateOfBirth": "2026-05-10",
                  "gender": "MALE",
                  "relationToHead": "CHILD",
                  "residenceType": "PERMANENT",
                  "changeType": "MOVE_IN",
                  "changeDate": "2026-05-09"
                }
                """;

        mockMvc.perform(post("/api/households/{id}/residents", householdId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_DATE_RANGE"))
                .andExpect(jsonPath("$.message").value("Ngày không hợp lệ so với các biến đổi trước đó"));
    }

    @Test
    void moveInBeforeHouseholdMoveInRejected() throws Exception {
        long householdId = createActiveHousehold("605", LocalDate.of(2026, 6, 1));

        String body = """
                {
                  "fullName": "Lê Thị Vợ",
                  "dateOfBirth": "1990-01-01",
                  "gender": "FEMALE",
                  "idNumber": "001090000605",
                  "relationToHead": "SPOUSE",
                  "residenceType": "PERMANENT",
                  "changeType": "MOVE_IN",
                  "changeDate": "2026-05-31"
                }
                """;

        mockMvc.perform(post("/api/households/{id}/residents", householdId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_DATE_RANGE"))
                .andExpect(jsonPath("$.message").value("Ngày không hợp lệ so với các biến đổi trước đó"));
    }

    @Test
    void addWithRelationHeadRejected() throws Exception {
        long householdId = createActiveHousehold("606", LocalDate.of(2026, 1, 1));

        String body = """
                {
                  "fullName": "Người Muốn Làm Chủ",
                  "dateOfBirth": "1987-01-01",
                  "gender": "MALE",
                  "idNumber": "001087000606",
                  "relationToHead": "HEAD",
                  "residenceType": "PERMANENT",
                  "changeType": "MOVE_IN",
                  "changeDate": "2026-06-01"
                }
                """;

        mockMvc.perform(post("/api/households/{id}/residents", householdId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_RELATIONS"))
                .andExpect(jsonPath("$.message").value("Đổi chủ hộ phải dùng thao tác đổi chủ hộ"));
    }

    @Test
    void addToEndedHouseholdRejected() throws Exception {
        long aptId = residenceTestData.apartment("607");
        long endedHouseholdId = residenceTestData.household(
                aptId,
                LocalDate.of(2025, 1, 1),
                LocalDate.of(2025, 12, 31)
        );

        String body = """
                {
                  "fullName": "Người Mới",
                  "dateOfBirth": "1990-01-01",
                  "gender": "FEMALE",
                  "idNumber": "001090000607",
                  "relationToHead": "SPOUSE",
                  "residenceType": "PERMANENT",
                  "changeType": "MOVE_IN",
                  "changeDate": "2026-02-01"
                }
                """;

        mockMvc.perform(post("/api/households/{id}/residents", endedHouseholdId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("HOUSEHOLD_ENDED"))
                .andExpect(jsonPath("$.message").value("Hộ đã chuyển đi, không thể thay đổi"));
    }

    @Test
    void duplicateIdNumberOfFormerResidentConflicts() throws Exception {
        long oldApt = residenceTestData.apartment("608");
        long oldHh = residenceTestData.household(oldApt, LocalDate.of(2025, 1, 1), LocalDate.of(2025, 6, 30));
        residenceTestData.resident(
                oldHh, "Cựu Cư Dân", LocalDate.of(1985, 1, 1), Gender.MALE,
                "001085000009", RelationToHead.HEAD, ResidenceType.PERMANENT, ResidentStatus.MOVED_OUT
        );

        long activeHh = createActiveHousehold("609", LocalDate.of(2026, 1, 1));
        Integer residentCountBefore = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM resident", Integer.class);

        String body = """
                {
                  "fullName": "Người Mới Trùng CCCD",
                  "dateOfBirth": "1985-01-01",
                  "gender": "MALE",
                  "idNumber": "001085000009",
                  "relationToHead": "SIBLING",
                  "residenceType": "PERMANENT",
                  "changeType": "MOVE_IN",
                  "changeDate": "2026-06-01"
                }
                """;

        mockMvc.perform(post("/api/households/{id}/residents", activeHh)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"))
                .andExpect(jsonPath("$.message").value("CCCD đã tồn tại"));

        Integer residentCountAfter = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM resident", Integer.class);
        assertEquals(residentCountBefore, residentCountAfter);
    }

    @Test
    void addTemporaryMoveInCreatesTempResidence() throws Exception {
        long householdId = createActiveHousehold("610", LocalDate.of(2026, 1, 1));

        String body = """
                {
                  "fullName": "Phạm Văn Tạm Trú",
                  "dateOfBirth": "1992-07-20",
                  "gender": "MALE",
                  "idNumber": "001092000610",
                  "relationToHead": "OTHER",
                  "residenceType": "TEMPORARY",
                  "changeType": "MOVE_IN",
                  "changeDate": "2026-06-01",
                  "note": "Đến ở nhờ",
                  "temporaryResidence": {
                    "fromDate": "2026-06-05",
                    "toDate": "2027-06-05",
                    "reason": "Đi công tác"
                  }
                }
                """;

        MvcResult result = mockMvc.perform(post("/api/households/{id}/residents", householdId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.residenceType").value("TEMPORARY"))
                .andExpect(jsonPath("$.relationToHead").value("OTHER"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andReturn();

        long residentId = objectMapper.readTree(result.getResponse().getContentAsString())
                .get("id").asLong();

        Map<String, Object> changeRow = jdbcTemplate.queryForMap(
                "SELECT type, change_date, relation_to_head, note FROM residence_change WHERE resident_id = ?",
                residentId
        );
        assertEquals("MOVE_IN", changeRow.get("type"));
        assertEquals(Date.valueOf(LocalDate.of(2026, 6, 1)), changeRow.get("change_date"));
        assertEquals("OTHER", changeRow.get("relation_to_head"));
        assertEquals("Đến ở nhờ", changeRow.get("note"));

        Map<String, Object> tempRow = jdbcTemplate.queryForMap(
                "SELECT from_date, to_date, reason FROM temp_residence WHERE resident_id = ?",
                residentId
        );
        assertEquals(Date.valueOf(LocalDate.of(2026, 6, 5)), tempRow.get("from_date"));
        assertEquals(Date.valueOf(LocalDate.of(2027, 6, 5)), tempRow.get("to_date"));
        assertEquals("Đi công tác", tempRow.get("reason"));
    }

    @Test
    void birthBeforeHouseholdMoveInRejected() throws Exception {
        long householdId = createActiveHousehold("611", LocalDate.of(2026, 6, 1));

        String body = """
                {
                  "fullName": "Nguyễn Văn Bé",
                  "dateOfBirth": "2026-05-31",
                  "gender": "MALE",
                  "relationToHead": "CHILD",
                  "residenceType": "PERMANENT",
                  "changeType": "BIRTH",
                  "changeDate": null
                }
                """;

        mockMvc.perform(post("/api/households/{id}/residents", householdId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_DATE_RANGE"))
                .andExpect(jsonPath("$.message").value("Ngày không hợp lệ so với các biến đổi trước đó"));
    }

    @Test
    void invalidChangeTypeIs400() throws Exception {
        long householdId = createActiveHousehold("612", LocalDate.of(2026, 1, 1));

        String body = """
                {
                  "fullName": "Nguyễn Văn X",
                  "dateOfBirth": "1990-01-01",
                  "gender": "MALE",
                  "relationToHead": "OTHER",
                  "residenceType": "PERMANENT",
                  "changeType": "DEATH",
                  "changeDate": "2026-06-01"
                }
                """;

        mockMvc.perform(post("/api/households/{id}/residents", householdId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[0].field").value("changeType"))
                .andExpect(jsonPath("$.errors[0].message").value("Loại biến đổi không hợp lệ"));
    }
}
