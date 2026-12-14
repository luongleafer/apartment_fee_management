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

import java.time.Clock;
import java.time.LocalDate;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TempAbsenceControllerTest {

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
    private String adminToken;
    private String accountantToken;

    @BeforeEach
    void setUp() {
        residenceTestData.clean();
        userAccountRepository.deleteAll();
        staff = testUsers.create("staff_ta", Role.STAFF, AccountStatus.ACTIVE, false);
        UserAccount admin = testUsers.create("admin_ta", Role.ADMIN, AccountStatus.ACTIVE, false);
        UserAccount accountant = testUsers.create("acc_ta", Role.ACCOUNTANT, AccountStatus.ACTIVE, false);
        staffToken = testUsers.tokenFor(staff);
        adminToken = testUsers.tokenFor(admin);
        accountantToken = testUsers.tokenFor(accountant);
    }

    @AfterEach
    void tearDown() {
        residenceTestData.clean();
    }

    private record ResidentFixture(long apartmentId, long householdId, long residentId) {
    }

    private ResidentFixture createResidentWithMoveIn(
            String apartmentCode,
            String fullName,
            ResidenceType residenceType,
            ResidentStatus status,
            LocalDate moveInDate
    ) {
        long aptId = residenceTestData.apartment(apartmentCode);
        long householdId = residenceTestData.household(aptId, moveInDate, null);
        long residentId = residenceTestData.resident(
                householdId,
                fullName,
                LocalDate.of(1990, 5, 10),
                Gender.MALE,
                null,
                RelationToHead.HEAD,
                residenceType,
                status
        );
        residenceTestData.change(
                residentId,
                ResidenceChangeType.MOVE_IN,
                householdId,
                null,
                null,
                RelationToHead.HEAD,
                moveInDate,
                staff.getId()
        );
        return new ResidentFixture(aptId, householdId, residentId);
    }

    private int countTempAbsences() {
        Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM temp_absence", Integer.class);
        return count != null ? count : 0;
    }

    @Test
    void permanentAndTemporaryResidentsCanRegister() throws Exception {
        ResidentFixture permanent = createResidentWithMoveIn(
                "1203", "Trần Văn A", ResidenceType.PERMANENT, ResidentStatus.ACTIVE, LocalDate.of(2026, 1, 1)
        );
        ResidentFixture temporary = createResidentWithMoveIn(
                "1204", "Nguyễn Thị B", ResidenceType.TEMPORARY, ResidentStatus.ACTIVE, LocalDate.of(2026, 1, 1)
        );

        String permanentBody = """
                {
                  "residentId": %d,
                  "fromDate": "2026-07-01",
                  "toDate": "2026-07-15",
                  "destination": "  Đà Nẵng  ",
                  "reason": "  Công tác  "
                }
                """.formatted(permanent.residentId());

        mockMvc.perform(post("/api/temp-absences")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(permanentBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(notNullValue()))
                .andExpect(jsonPath("$.residentId").value(permanent.residentId()))
                .andExpect(jsonPath("$.residentFullName").value("Trần Văn A"))
                .andExpect(jsonPath("$.householdId").value(permanent.householdId()))
                .andExpect(jsonPath("$.apartmentCode").value("1203"))
                .andExpect(jsonPath("$.fromDate").value("2026-07-01"))
                .andExpect(jsonPath("$.toDate").value("2026-07-15"))
                .andExpect(jsonPath("$.destination").value("Đà Nẵng"))
                .andExpect(jsonPath("$.reason").value("Công tác"));

        String temporaryBody = """
                {
                  "residentId": %d,
                  "fromDate": "2026-08-01",
                  "toDate": "2026-08-10",
                  "destination": "   ",
                  "reason": "Về quê"
                }
                """.formatted(temporary.residentId());

        mockMvc.perform(post("/api/temp-absences")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(temporaryBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(notNullValue()))
                .andExpect(jsonPath("$.residentId").value(temporary.residentId()))
                .andExpect(jsonPath("$.residentFullName").value("Nguyễn Thị B"))
                .andExpect(jsonPath("$.householdId").value(temporary.householdId()))
                .andExpect(jsonPath("$.apartmentCode").value("1204"))
                .andExpect(jsonPath("$.fromDate").value("2026-08-01"))
                .andExpect(jsonPath("$.toDate").value("2026-08-10"))
                .andExpect(jsonPath("$.destination").value(nullValue()))
                .andExpect(jsonPath("$.reason").value("Về quê"));

        assertEquals(2, countTempAbsences());
    }

    @Test
    void overlapRejected() throws Exception {
        ResidentFixture fixture = createResidentWithMoveIn(
                "1205", "Lê Văn C", ResidenceType.TEMPORARY, ResidentStatus.ACTIVE, LocalDate.of(2025, 1, 1)
        );
        residenceTestData.tempAbsence(
                fixture.residentId(), LocalDate.of(2026, 1, 1), LocalDate.of(2026, 6, 30)
        );
        // Existing temp residence overlapping the new absence window must NOT conflict (independent types)
        residenceTestData.tempResidence(
                fixture.residentId(), LocalDate.of(2026, 7, 1), LocalDate.of(2026, 12, 31)
        );

        // Touching end boundary (fromDate == existing toDate) -> 409
        String overlapEndBody = """
                {
                  "residentId": %d,
                  "fromDate": "2026-06-30",
                  "toDate": "2026-12-31",
                  "destination": "Hải Phòng",
                  "reason": "Chạm ngày cuối"
                }
                """.formatted(fixture.residentId());

        mockMvc.perform(post("/api/temp-absences")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(overlapEndBody))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"))
                .andExpect(jsonPath("$.message").value("Thời gian tạm vắng trùng với lần đăng ký khác"));

        // Touching start boundary (toDate == existing fromDate) -> 409
        String overlapStartBody = """
                {
                  "residentId": %d,
                  "fromDate": "2025-11-01",
                  "toDate": "2026-01-01",
                  "destination": "Huế",
                  "reason": "Chạm ngày đầu"
                }
                """.formatted(fixture.residentId());

        mockMvc.perform(post("/api/temp-absences")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(overlapStartBody))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"))
                .andExpect(jsonPath("$.message").value("Thời gian tạm vắng trùng với lần đăng ký khác"));

        assertEquals(1, countTempAbsences());

        // Starting on existing temp_absence toDate + 1 day, while overlapping own temp_residence -> 201
        String overlappingTempResidenceBody = """
                {
                  "residentId": %d,
                  "fromDate": "2026-07-01",
                  "toDate": "2026-09-30",
                  "destination": "TP.HCM",
                  "reason": "Công tác dài ngày"
                }
                """.formatted(fixture.residentId());

        mockMvc.perform(post("/api/temp-absences")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(overlappingTempResidenceBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fromDate").value("2026-07-01"))
                .andExpect(jsonPath("$.toDate").value("2026-09-30"))
                .andExpect(jsonPath("$.destination").value("TP.HCM"));

        assertEquals(2, countTempAbsences());
    }

    @Test
    void inactiveRejected() throws Exception {
        ResidentFixture movedOut = createResidentWithMoveIn(
                "1206", "Phạm Văn D", ResidenceType.PERMANENT, ResidentStatus.MOVED_OUT, LocalDate.of(2026, 1, 1)
        );
        ResidentFixture deceased = createResidentWithMoveIn(
                "1207", "Phạm Văn E", ResidenceType.TEMPORARY, ResidentStatus.DECEASED, LocalDate.of(2026, 1, 1)
        );

        String movedOutBody = """
                {
                  "residentId": %d,
                  "fromDate": "2026-07-01",
                  "toDate": "2026-07-15",
                  "destination": "Hà Nội"
                }
                """.formatted(movedOut.residentId());

        mockMvc.perform(post("/api/temp-absences")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(movedOutBody))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("RESIDENT_INACTIVE"))
                .andExpect(jsonPath("$.message").value("Nhân khẩu không còn ở BlueMoon, không thể thay đổi"));

        String deceasedBody = """
                {
                  "residentId": %d,
                  "fromDate": "2026-07-01",
                  "toDate": "2026-07-15",
                  "destination": "Hà Nội"
                }
                """.formatted(deceased.residentId());

        mockMvc.perform(post("/api/temp-absences")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(deceasedBody))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("RESIDENT_INACTIVE"))
                .andExpect(jsonPath("$.message").value("Nhân khẩu không còn ở BlueMoon, không thể thay đổi"));

        assertEquals(0, countTempAbsences());
    }

    @Test
    void fromDateBeforeLatestEntryRejected() throws Exception {
        ResidentFixture fixture = createResidentWithMoveIn(
                "1208", "Hoàng Thị F", ResidenceType.PERMANENT, ResidentStatus.ACTIVE, LocalDate.of(2026, 3, 1)
        );

        // fromDate before latest MOVE_IN -> 422 INVALID_DATE_RANGE
        String beforeEntryBody = """
                {
                  "residentId": %d,
                  "fromDate": "2026-02-28",
                  "toDate": "2026-06-30",
                  "destination": "Đà Lạt"
                }
                """.formatted(fixture.residentId());

        mockMvc.perform(post("/api/temp-absences")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(beforeEntryBody))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_DATE_RANGE"))
                .andExpect(jsonPath("$.message").value("Thời hạn tạm vắng không hợp lệ"));

        // toDate < fromDate -> 422 INVALID_DATE_RANGE
        String invertedRangeBody = """
                {
                  "residentId": %d,
                  "fromDate": "2026-05-10",
                  "toDate": "2026-05-09",
                  "destination": "Đà Lạt"
                }
                """.formatted(fixture.residentId());

        mockMvc.perform(post("/api/temp-absences")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invertedRangeBody))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_DATE_RANGE"))
                .andExpect(jsonPath("$.message").value("Thời hạn tạm vắng không hợp lệ"));

        assertEquals(0, countTempAbsences());

        // Future fromDate is allowed -> 201
        LocalDate futureFrom = LocalDate.now(clock).plusDays(30);
        LocalDate futureTo = futureFrom.plusDays(15);
        String futureBody = """
                {
                  "residentId": %d,
                  "fromDate": "%s",
                  "toDate": "%s",
                  "destination": "Cần Thơ",
                  "reason": "Du lịch"
                }
                """.formatted(fixture.residentId(), futureFrom, futureTo);

        mockMvc.perform(post("/api/temp-absences")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(futureBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fromDate").value(futureFrom.toString()))
                .andExpect(jsonPath("$.toDate").value(futureTo.toString()))
                .andExpect(jsonPath("$.destination").value("Cần Thơ"));

        assertEquals(1, countTempAbsences());
    }

    @Test
    void unknownResidentNotFoundAndValidationErrors() throws Exception {
        // Unknown residentId -> 404
        String unknownBody = """
                {
                  "residentId": 999999,
                  "fromDate": "2026-07-01",
                  "toDate": "2026-07-15"
                }
                """;

        mockMvc.perform(post("/api/temp-absences")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(unknownBody))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Không tìm thấy nhân khẩu"));

        // Missing toDate -> 400
        String missingToDateBody = """
                {
                  "residentId": 1,
                  "fromDate": "2026-07-01"
                }
                """;

        mockMvc.perform(post("/api/temp-absences")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(missingToDateBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors", hasSize(1)))
                .andExpect(jsonPath("$.errors[0].field").value("toDate"))
                .andExpect(jsonPath("$.errors[0].message").value("Không được để trống"));

        // destination 256 chars -> 400
        String longDestination = "a".repeat(256);
        String longDestinationBody = """
                {
                  "residentId": 1,
                  "fromDate": "2026-07-01",
                  "toDate": "2026-07-15",
                  "destination": "%s"
                }
                """.formatted(longDestination);

        mockMvc.perform(post("/api/temp-absences")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(longDestinationBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors", hasSize(1)))
                .andExpect(jsonPath("$.errors[0].field").value("destination"))
                .andExpect(jsonPath("$.errors[0].message").value("Tối đa 255 ký tự"));

        // reason 256 chars -> 400
        String longReason = "b".repeat(256);
        String longReasonBody = """
                {
                  "residentId": 1,
                  "fromDate": "2026-07-01",
                  "toDate": "2026-07-15",
                  "reason": "%s"
                }
                """.formatted(longReason);

        mockMvc.perform(post("/api/temp-absences")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(longReasonBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors", hasSize(1)))
                .andExpect(jsonPath("$.errors[0].field").value("reason"))
                .andExpect(jsonPath("$.errors[0].message").value("Tối đa 255 ký tự"));

        // Unknown property "status" -> 400
        String unknownPropertyBody = """
                {
                  "residentId": 1,
                  "fromDate": "2026-07-01",
                  "toDate": "2026-07-15",
                  "status": "ACTIVE"
                }
                """;

        mockMvc.perform(post("/api/temp-absences")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(unknownPropertyBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void accountantCannotCreateAndCanList() throws Exception {
        ResidentFixture fixture = createResidentWithMoveIn(
                "1209", "Vũ Văn G", ResidenceType.PERMANENT, ResidentStatus.ACTIVE, LocalDate.of(2026, 1, 1)
        );
        residenceTestData.tempAbsence(
                fixture.residentId(), LocalDate.of(2026, 1, 1), LocalDate.of(2026, 6, 30)
        );

        String body = """
                {
                  "residentId": %d,
                  "fromDate": "2026-07-01",
                  "toDate": "2026-07-15",
                  "destination": "Nha Trang"
                }
                """.formatted(fixture.residentId());

        // Unauthenticated -> 401
        mockMvc.perform(post("/api/temp-absences")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/temp-absences"))
                .andExpect(status().isUnauthorized());

        // ACCOUNTANT POST -> 403
        mockMvc.perform(post("/api/temp-absences")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden());

        // ACCOUNTANT GET -> 200
        mockMvc.perform(get("/api/temp-absences")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)));

        // ADMIN POST -> 201
        mockMvc.perform(post("/api/temp-absences")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated());
    }

    @Test
    void listCurrentExcludesMovedOutResident() throws Exception {
        LocalDate today = LocalDate.now(clock);

        ResidentFixture r1 = createResidentWithMoveIn(
                "1301", "Trần Văn Một", ResidenceType.PERMANENT, ResidentStatus.ACTIVE, today.minusMonths(12)
        );
        ResidentFixture r2 = createResidentWithMoveIn(
                "1302", "Lê Thị Hai", ResidenceType.TEMPORARY, ResidentStatus.ACTIVE, today.minusMonths(12)
        );
        ResidentFixture rMovedOut = createResidentWithMoveIn(
                "1303", "Phạm Văn Đã Đi", ResidenceType.PERMANENT, ResidentStatus.MOVED_OUT, today.minusMonths(12)
        );

        long ta1Past = residenceTestData.tempAbsence(
                r1.residentId(), today.minusDays(60), today.minusDays(30)
        );
        long ta1Current = residenceTestData.tempAbsence(
                r1.residentId(), today.minusDays(10), today.plusDays(20)
        );
        // Same fromDate as ta1Current, inserted later -> higher id, must appear before ta1Current under default sort
        long ta2CurrentSameFrom = residenceTestData.tempAbsence(
                r2.residentId(), today.minusDays(10), today.plusDays(5)
        );
        long taMovedOutCovering = residenceTestData.tempAbsence(
                rMovedOut.residentId(), today.minusDays(20), today.plusDays(30)
        );
        long ta1Future = residenceTestData.tempAbsence(
                r1.residentId(), today.plusDays(30), today.plusDays(90)
        );

        // Unfiltered list includes MOVED_OUT resident and sorts by fromDate,desc then id,desc
        mockMvc.perform(get("/api/temp-absences")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.content[*].id", contains(
                        (int) ta1Future,
                        (int) ta2CurrentSameFrom,
                        (int) ta1Current,
                        (int) taMovedOutCovering,
                        (int) ta1Past
                )))
                .andExpect(jsonPath("$.content[0].residentFullName").value("Trần Văn Một"))
                .andExpect(jsonPath("$.content[0].householdId").value(r1.householdId()))
                .andExpect(jsonPath("$.content[0].apartmentCode").value("1301"));

        // Filter by current=true excludes past, future, and MOVED_OUT resident even when window covers today
        mockMvc.perform(get("/api/temp-absences")
                        .param("current", "true")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id", contains((int) ta2CurrentSameFrom, (int) ta1Current)));

        // current=false returns all including MOVED_OUT
        mockMvc.perform(get("/api/temp-absences")
                        .param("current", "false")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(5));

        // Filter by residentId
        mockMvc.perform(get("/api/temp-absences")
                        .param("residentId", String.valueOf(r1.residentId()))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id", contains((int) ta1Future, (int) ta1Current, (int) ta1Past)));

        // Filter by householdId
        mockMvc.perform(get("/api/temp-absences")
                        .param("householdId", String.valueOf(r2.householdId()))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id", contains((int) ta2CurrentSameFrom)));

        // Sort by toDate,asc
        mockMvc.perform(get("/api/temp-absences")
                        .param("sort", "toDate,asc")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id", contains(
                        (int) ta1Past,
                        (int) ta2CurrentSameFrom,
                        (int) ta1Current,
                        (int) taMovedOutCovering,
                        (int) ta1Future
                )));

        // Disallowed sort field -> 400
        mockMvc.perform(get("/api/temp-absences")
                        .param("sort", "destination")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value("Dữ liệu không hợp lệ"));

        // ignorecase on date sort field -> 400
        mockMvc.perform(get("/api/temp-absences")
                        .param("sort", "fromDate,desc,ignorecase")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }
}
