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
class HouseholdControllerTest {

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
    private String staffToken;
    private String accountantToken;

    @BeforeEach
    void setUp() {
        residenceTestData.clean();
        userAccountRepository.deleteAll();
        staff = testUsers.create("staff_hh", Role.STAFF, AccountStatus.ACTIVE, false);
        UserAccount accountant = testUsers.create("acc_hh", Role.ACCOUNTANT, AccountStatus.ACTIVE, false);
        staffToken = testUsers.tokenFor(staff);
        accountantToken = testUsers.tokenFor(accountant);
    }

    @AfterEach
    void tearDown() {
        residenceTestData.clean();
    }

    @Test
    void createHouseholdWithNewPermanentHead() throws Exception {
        long aptId = residenceTestData.apartment("1203");

        String body = """
                {
                  "apartmentId": %d,
                  "moveInDate": "2026-12-10",
                  "note": "  Chuyển đến từ Hà Đông  ",
                  "head": {
                    "fullName": "  Trần Văn A  ",
                    "dateOfBirth": "1985-03-02",
                    "gender": "MALE",
                    "idNumber": "001085000001",
                    "residenceType": "PERMANENT",
                    "temporaryResidence": null
                  }
                }
                """.formatted(aptId);

        MvcResult result = mockMvc.perform(post("/api/households")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.apartmentId").value(aptId))
                .andExpect(jsonPath("$.apartmentCode").value("1203"))
                .andExpect(jsonPath("$.moveInDate").value("2026-12-10"))
                .andExpect(jsonPath("$.moveOutDate").value(nullValue()))
                .andExpect(jsonPath("$.head.fullName").value("Trần Văn A"))
                .andExpect(jsonPath("$.activeMemberCount").value(1))
                .andExpect(jsonPath("$.members", hasSize(1)))
                .andExpect(jsonPath("$.members[0].fullName").value("Trần Văn A"))
                .andExpect(jsonPath("$.members[0].dateOfBirth").value("1985-03-02"))
                .andExpect(jsonPath("$.members[0].gender").value("MALE"))
                .andExpect(jsonPath("$.members[0].idNumber").value("001085000001"))
                .andExpect(jsonPath("$.members[0].relationToHead").value("HEAD"))
                .andExpect(jsonPath("$.members[0].residenceType").value("PERMANENT"))
                .andExpect(jsonPath("$.members[0].status").value("ACTIVE"))
                .andReturn();

        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        long householdId = json.get("id").asLong();
        long headId = json.get("head").get("id").asLong();
        assertEquals(headId, json.get("members").get(0).get("id").asLong());

        Map<String, Object> hhRow = jdbcTemplate.queryForMap(
                "SELECT apartment_id, move_in_date, move_out_date FROM household WHERE id = ?",
                householdId
        );
        assertEquals(aptId, ((Number) hhRow.get("apartment_id")).longValue());
        assertEquals(Date.valueOf(LocalDate.of(2026, 12, 10)), hhRow.get("move_in_date"));
        assertNull(hhRow.get("move_out_date"));

        Map<String, Object> resRow = jdbcTemplate.queryForMap(
                "SELECT household_id, relation_to_head, residence_type, status FROM resident WHERE id = ?",
                headId
        );
        assertEquals(householdId, ((Number) resRow.get("household_id")).longValue());
        assertEquals("HEAD", resRow.get("relation_to_head"));
        assertEquals("PERMANENT", resRow.get("residence_type"));
        assertEquals("ACTIVE", resRow.get("status"));

        Integer changeCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM residence_change WHERE household_id = ?",
                Integer.class,
                householdId
        );
        assertEquals(1, changeCount);

        Map<String, Object> changeRow = jdbcTemplate.queryForMap(
                """
                        SELECT resident_id, type, household_id, from_household_id, previous_head_id,
                               relation_to_head, change_date, note, recorded_by, created_at
                        FROM residence_change
                        WHERE household_id = ?
                        """,
                householdId
        );
        assertEquals(headId, ((Number) changeRow.get("resident_id")).longValue());
        assertEquals("MOVE_IN", changeRow.get("type"));
        assertEquals(householdId, ((Number) changeRow.get("household_id")).longValue());
        assertNull(changeRow.get("from_household_id"));
        assertNull(changeRow.get("previous_head_id"));
        assertEquals("HEAD", changeRow.get("relation_to_head"));
        assertEquals(Date.valueOf(LocalDate.of(2026, 12, 10)), changeRow.get("change_date"));
        assertEquals("Chuyển đến từ Hà Đông", changeRow.get("note"));
        assertEquals(staff.getId(), ((Number) changeRow.get("recorded_by")).longValue());
        Timestamp createdAt = (Timestamp) changeRow.get("created_at");
        assertNotNull(createdAt);
        assertEquals(0, createdAt.toLocalDateTime().getNano());

        String aptStatus = jdbcTemplate.queryForObject(
                "SELECT status FROM apartment WHERE id = ?",
                String.class,
                aptId
        );
        assertEquals("OCCUPIED", aptStatus);
    }

    @Test
    void createHouseholdWithTemporaryHeadDefaultsFromDate() throws Exception {
        long aptId = residenceTestData.apartment("1204");

        String body = """
                {
                  "apartmentId": %d,
                  "moveInDate": "2026-12-10",
                  "note": null,
                  "head": {
                    "fullName": "Nguyễn Thị Thuê",
                    "dateOfBirth": "1990-05-15",
                    "gender": "FEMALE",
                    "idNumber": "001090000002",
                    "residenceType": "TEMPORARY",
                    "temporaryResidence": {
                      "fromDate": null,
                      "toDate": "2027-06-30",
                      "reason": "Thuê nhà"
                    }
                  }
                }
                """.formatted(aptId);

        MvcResult result = mockMvc.perform(post("/api/households")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.members[0].residenceType").value("TEMPORARY"))
                .andReturn();

        long headId = objectMapper.readTree(result.getResponse().getContentAsString())
                .get("head").get("id").asLong();

        Integer tempCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM temp_residence WHERE resident_id = ?",
                Integer.class,
                headId
        );
        assertEquals(1, tempCount);

        Map<String, Object> tempRow = jdbcTemplate.queryForMap(
                "SELECT from_date, to_date, reason FROM temp_residence WHERE resident_id = ?",
                headId
        );
        assertEquals(Date.valueOf(LocalDate.of(2026, 12, 10)), tempRow.get("from_date"));
        assertEquals(Date.valueOf(LocalDate.of(2027, 6, 30)), tempRow.get("to_date"));
        assertEquals("Thuê nhà", tempRow.get("reason"));
    }

    @Test
    void temporaryHeadWithExplicitFromDateBeforeMoveInRejected() throws Exception {
        long aptId = residenceTestData.apartment("1205");

        String body = """
                {
                  "apartmentId": %d,
                  "moveInDate": "2026-12-10",
                  "note": null,
                  "head": {
                    "fullName": "Nguyễn Văn B",
                    "dateOfBirth": "1990-05-15",
                    "gender": "MALE",
                    "idNumber": "001090000003",
                    "residenceType": "TEMPORARY",
                    "temporaryResidence": {
                      "fromDate": "2026-12-09",
                      "toDate": "2027-06-30",
                      "reason": "Thuê nhà"
                    }
                  }
                }
                """.formatted(aptId);

        mockMvc.perform(post("/api/households")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_DATE_RANGE"))
                .andExpect(jsonPath("$.message").value("Thời hạn tạm trú không hợp lệ"));

        assertEquals(0, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM household", Integer.class));
        assertEquals(0, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM resident", Integer.class));
        assertEquals(0, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM temp_residence", Integer.class));
        assertEquals(
                "VACANT",
                jdbcTemplate.queryForObject("SELECT status FROM apartment WHERE id = ?", String.class, aptId)
        );
    }

    @Test
    void temporaryResidenceWithPermanentIs400() throws Exception {
        long aptId = residenceTestData.apartment("1206");

        String body = """
                {
                  "apartmentId": %d,
                  "moveInDate": "2026-12-10",
                  "note": null,
                  "head": {
                    "fullName": "Trần Văn C",
                    "dateOfBirth": "1985-03-02",
                    "gender": "MALE",
                    "idNumber": "001085000004",
                    "residenceType": "PERMANENT",
                    "temporaryResidence": {
                      "fromDate": null,
                      "toDate": "2027-06-30",
                      "reason": "Thuê nhà"
                    }
                  }
                }
                """.formatted(aptId);

        mockMvc.perform(post("/api/households")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value("Dữ liệu không hợp lệ"))
                .andExpect(jsonPath("$.errors", hasSize(1)))
                .andExpect(jsonPath("$.errors[0].field").value("head.temporaryResidence"))
                .andExpect(jsonPath("$.errors[0].message").value("Trường này không dùng cho trường hợp này"));
    }

    @Test
    void temporaryWithoutInputIs400() throws Exception {
        long aptId = residenceTestData.apartment("1207");

        String body = """
                {
                  "apartmentId": %d,
                  "moveInDate": "2026-12-10",
                  "note": null,
                  "head": {
                    "fullName": "Trần Văn D",
                    "dateOfBirth": "1985-03-02",
                    "gender": "MALE",
                    "idNumber": "001085000005",
                    "residenceType": "TEMPORARY",
                    "temporaryResidence": null
                  }
                }
                """.formatted(aptId);

        mockMvc.perform(post("/api/households")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors", hasSize(1)))
                .andExpect(jsonPath("$.errors[0].field").value("head.temporaryResidence"))
                .andExpect(jsonPath("$.errors[0].message").value("Không được để trống"));
    }

    @Test
    void newHeadMissingFullNameIs400() throws Exception {
        long aptId = residenceTestData.apartment("1208");

        String body = """
                {
                  "apartmentId": %d,
                  "moveInDate": "2026-12-10",
                  "note": null,
                  "head": {
                    "fullName": "   ",
                    "dateOfBirth": "1985-03-02",
                    "gender": "MALE",
                    "idNumber": "001085000006",
                    "residenceType": "PERMANENT"
                  }
                }
                """.formatted(aptId);

        mockMvc.perform(post("/api/households")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors", hasSize(1)))
                .andExpect(jsonPath("$.errors[0].field").value("head.fullName"))
                .andExpect(jsonPath("$.errors[0].message").value("Không được để trống"));
    }

    @Test
    void futureMoveInDateIs400() throws Exception {
        long aptId = residenceTestData.apartment("1209");
        LocalDate futureDate = LocalDate.now(clock).plusDays(2);

        String body = """
                {
                  "apartmentId": %d,
                  "moveInDate": "%s",
                  "note": null,
                  "head": {
                    "fullName": "Trần Văn E",
                    "dateOfBirth": "1985-03-02",
                    "gender": "MALE",
                    "idNumber": "001085000007",
                    "residenceType": "PERMANENT"
                  }
                }
                """.formatted(aptId, futureDate);

        mockMvc.perform(post("/api/households")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[0].field").value("moveInDate"))
                .andExpect(jsonPath("$.errors[0].message").value("Ngày không được ở tương lai"));
    }

    @Test
    void apartmentWithActiveHouseholdIs409() throws Exception {
        long aptId = residenceTestData.apartment("1210");
        residenceTestData.household(aptId, LocalDate.of(2026, 1, 1), null);

        String body = """
                {
                  "apartmentId": %d,
                  "moveInDate": "2026-12-10",
                  "note": null,
                  "head": {
                    "fullName": "Trần Văn F",
                    "dateOfBirth": "1985-03-02",
                    "gender": "MALE",
                    "idNumber": "001085000008",
                    "residenceType": "PERMANENT"
                  }
                }
                """.formatted(aptId);

        mockMvc.perform(post("/api/households")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"))
                .andExpect(jsonPath("$.message").value("Căn hộ đang có hộ ở"));
    }

    @Test
    void unknownApartmentIs404() throws Exception {
        String body = """
                {
                  "apartmentId": 999999,
                  "moveInDate": "2026-12-10",
                  "note": null,
                  "head": {
                    "fullName": "Trần Văn G",
                    "dateOfBirth": "1985-03-02",
                    "gender": "MALE",
                    "idNumber": "001085000009",
                    "residenceType": "PERMANENT"
                  }
                }
                """;

        mockMvc.perform(post("/api/households")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Không tìm thấy căn hộ"));
    }

    @Test
    void accountantCannotCreate() throws Exception {
        long aptId = residenceTestData.apartment("1211");

        String body = """
                {
                  "apartmentId": %d,
                  "moveInDate": "2026-12-10",
                  "note": null,
                  "head": {
                    "fullName": "Trần Văn H",
                    "dateOfBirth": "1985-03-02",
                    "gender": "MALE",
                    "idNumber": "001085000010",
                    "residenceType": "PERMANENT"
                  }
                }
                """.formatted(aptId);

        mockMvc.perform(post("/api/households")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void unknownFieldIs400() throws Exception {
        long aptId = residenceTestData.apartment("1212");

        String body = """
                {
                  "apartmentId": %d,
                  "moveInDate": "2026-12-10",
                  "note": null,
                  "head": {
                    "fullName": "Trần Văn I",
                    "dateOfBirth": "1985-03-02",
                    "gender": "MALE",
                    "idNumber": "001085000011",
                    "residenceType": "PERMANENT",
                    "status": "ACTIVE"
                  }
                }
                """.formatted(aptId);

        mockMvc.perform(post("/api/households")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value("Dữ liệu không hợp lệ"));
    }

    @Test
    void duplicateHeadIdNumberIs409() throws Exception {
        long existingApt = residenceTestData.apartment("1101");
        long existingHh = residenceTestData.household(existingApt, LocalDate.of(2026, 1, 1), null);
        residenceTestData.resident(
                existingHh, "Người Đã Có", LocalDate.of(1985, 3, 2), Gender.MALE,
                "001085000012", RelationToHead.HEAD, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );

        long targetApt = residenceTestData.apartment("1213");

        String body = """
                {
                  "apartmentId": %d,
                  "moveInDate": "2026-12-10",
                  "note": null,
                  "head": {
                    "fullName": "Trần Văn Trùng",
                    "dateOfBirth": "1986-04-05",
                    "gender": "MALE",
                    "idNumber": "001085000012",
                    "residenceType": "PERMANENT"
                  }
                }
                """.formatted(targetApt);

        mockMvc.perform(post("/api/households")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"))
                .andExpect(jsonPath("$.message").value("CCCD đã tồn tại"));

        assertEquals(
                0,
                jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM household WHERE apartment_id = ?",
                        Integer.class,
                        targetApt
                )
        );
    }

    @Test
    void newPersonHeadWithNewHeadIs400() throws Exception {
        long aptId = residenceTestData.apartment("1214");

        String body = """
                {
                  "apartmentId": %d,
                  "moveInDate": "2026-12-10",
                  "note": null,
                  "head": {
                    "fullName": "Trần Văn J",
                    "dateOfBirth": "1985-03-02",
                    "gender": "MALE",
                    "idNumber": "001085000013",
                    "residenceType": "PERMANENT",
                    "newHead": {
                      "residentId": 43,
                      "relations": []
                    }
                  }
                }
                """.formatted(aptId);

        mockMvc.perform(post("/api/households")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors", hasSize(1)))
                .andExpect(jsonPath("$.errors[0].field").value("head.newHead"))
                .andExpect(jsonPath("$.errors[0].message").value("Trường này không dùng cho trường hợp này"));
    }

    @Test
    void newHeadMissingGenderUsesFieldMessage() throws Exception {
        long aptId = residenceTestData.apartment("1215");

        String body = """
                {
                  "apartmentId": %d,
                  "moveInDate": "2026-12-10",
                  "note": null,
                  "head": {
                    "fullName": "Trần Văn K",
                    "dateOfBirth": "1985-03-02",
                    "gender": null,
                    "idNumber": "001085000014",
                    "residenceType": "PERMANENT"
                  }
                }
                """.formatted(aptId);

        mockMvc.perform(post("/api/households")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors", hasSize(1)))
                .andExpect(jsonPath("$.errors[0].field").value("head.gender"))
                .andExpect(jsonPath("$.errors[0].message").value("Vui lòng chọn giới tính"));
    }

    @Test
    void newHeadBornAfterMoveInDateRejected() throws Exception {
        long aptId = residenceTestData.apartment("1216");

        String body = """
                {
                  "apartmentId": %d,
                  "moveInDate": "2026-12-10",
                  "note": null,
                  "head": {
                    "fullName": "Trần Văn Sinh Muộn",
                    "dateOfBirth": "2026-12-11",
                    "gender": "MALE",
                    "idNumber": "001085000016",
                    "residenceType": "PERMANENT"
                  }
                }
                """.formatted(aptId);

        mockMvc.perform(post("/api/households")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_DATE_RANGE"))
                .andExpect(jsonPath("$.message").value("Ngày không hợp lệ so với các biến đổi trước đó"));

        assertEquals(0, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM household", Integer.class));
        assertEquals(0, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM resident", Integer.class));
        assertEquals(0, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM residence_change", Integer.class));
        assertEquals(
                "VACANT",
                jdbcTemplate.queryForObject("SELECT status FROM apartment WHERE id = ?", String.class, aptId)
        );
    }

    @Test
    void temporaryHeadWithToDateBeforeFromDateRejected() throws Exception {
        long aptId = residenceTestData.apartment("1217");

        String body = """
                {
                  "apartmentId": %d,
                  "moveInDate": "2026-12-10",
                  "note": null,
                  "head": {
                    "fullName": "Nguyễn Thị Tạm Trú",
                    "dateOfBirth": "1990-05-15",
                    "gender": "FEMALE",
                    "idNumber": "001090000017",
                    "residenceType": "TEMPORARY",
                    "temporaryResidence": {
                      "fromDate": "2026-12-15",
                      "toDate": "2026-12-14",
                      "reason": "Thuê nhà"
                    }
                  }
                }
                """.formatted(aptId);

        mockMvc.perform(post("/api/households")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_DATE_RANGE"))
                .andExpect(jsonPath("$.message").value("Thời hạn tạm trú không hợp lệ"));

        assertEquals(0, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM household", Integer.class));
        assertEquals(0, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM resident", Integer.class));
        assertEquals(0, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM residence_change", Integer.class));
        assertEquals(0, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM temp_residence", Integer.class));
        assertEquals(
                "VACANT",
                jdbcTemplate.queryForObject("SELECT status FROM apartment WHERE id = ?", String.class, aptId)
        );
    }

    @Test
    void duplicateHeadIdNumberOfDeceasedResidentIs409() throws Exception {
        long existingApt = residenceTestData.apartment("1102");
        long existingHh = residenceTestData.household(existingApt, LocalDate.of(2025, 1, 1), LocalDate.of(2025, 12, 1));
        residenceTestData.resident(
                existingHh, "Người Đã Mất", LocalDate.of(1950, 1, 1), Gender.MALE,
                "001050000018", RelationToHead.HEAD, ResidenceType.PERMANENT, ResidentStatus.DECEASED
        );

        long targetApt = residenceTestData.apartment("1218");

        String body = """
                {
                  "apartmentId": %d,
                  "moveInDate": "2026-12-10",
                  "note": null,
                  "head": {
                    "fullName": "Trần Văn Trùng CCCD",
                    "dateOfBirth": "1986-04-05",
                    "gender": "MALE",
                    "idNumber": "001050000018",
                    "residenceType": "PERMANENT"
                  }
                }
                """.formatted(targetApt);

        mockMvc.perform(post("/api/households")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"))
                .andExpect(jsonPath("$.message").value("CCCD đã tồn tại"));

        assertEquals(
                0,
                jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM household WHERE apartment_id = ?",
                        Integer.class,
                        targetApt
                )
        );
        assertEquals(1, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM resident", Integer.class));
        assertEquals(0, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM residence_change", Integer.class));
        assertEquals(
                "VACANT",
                jdbcTemplate.queryForObject("SELECT status FROM apartment WHERE id = ?", String.class, targetApt)
        );
    }

    @Test
    void createHouseholdBeforePreviousHouseholdMoveOutRejected() throws Exception {
        long aptId = residenceTestData.apartment("1219");
        residenceTestData.household(aptId, LocalDate.of(2025, 1, 1), LocalDate.of(2025, 6, 30));
        residenceTestData.household(aptId, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 5));

        String overlappingBody = """
                {
                  "apartmentId": %d,
                  "moveInDate": "2026-12-04",
                  "note": null,
                  "head": {
                    "fullName": "Trần Văn Chồng Ngày",
                    "dateOfBirth": "1986-04-05",
                    "gender": "MALE",
                    "idNumber": "001086000019",
                    "residenceType": "PERMANENT"
                  }
                }
                """.formatted(aptId);

        mockMvc.perform(post("/api/households")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(overlappingBody))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_DATE_RANGE"))
                .andExpect(jsonPath("$.message").value("Ngày không hợp lệ so với các biến đổi trước đó"));

        assertEquals(2, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM household", Integer.class));
        assertEquals(0, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM resident", Integer.class));
        assertEquals(0, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM residence_change", Integer.class));
        assertEquals(
                "VACANT",
                jdbcTemplate.queryForObject("SELECT status FROM apartment WHERE id = ?", String.class, aptId)
        );

        // Boundary: equal to latest previous move_out_date (2026-12-05) is allowed
        String sameDayBody = """
                {
                  "apartmentId": %d,
                  "moveInDate": "2026-12-05",
                  "note": null,
                  "head": {
                    "fullName": "Trần Văn Cùng Ngày",
                    "dateOfBirth": "1986-04-05",
                    "gender": "MALE",
                    "idNumber": "001086000019",
                    "residenceType": "PERMANENT"
                  }
                }
                """.formatted(aptId);

        mockMvc.perform(post("/api/households")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(sameDayBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.apartmentId").value(aptId))
                .andExpect(jsonPath("$.moveInDate").value("2026-12-05"));

        assertEquals(3, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM household", Integer.class));
        assertEquals(1, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM resident", Integer.class));
        assertEquals(1, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM residence_change", Integer.class));
        assertEquals(
                "OCCUPIED",
                jdbcTemplate.queryForObject("SELECT status FROM apartment WHERE id = ?", String.class, aptId)
        );
    }
}
