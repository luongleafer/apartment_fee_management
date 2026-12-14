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
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TempResidenceControllerTest {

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
        staff = testUsers.create("staff_tr", Role.STAFF, AccountStatus.ACTIVE, false);
        UserAccount admin = testUsers.create("admin_tr", Role.ADMIN, AccountStatus.ACTIVE, false);
        UserAccount accountant = testUsers.create("acc_tr", Role.ACCOUNTANT, AccountStatus.ACTIVE, false);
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

    private int countTempResidences() {
        Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM temp_residence", Integer.class);
        return count != null ? count : 0;
    }

    @Test
    void createExtendsTemporaryResident() throws Exception {
        ResidentFixture fixture = createResidentWithMoveIn(
                "1203", "Trần Văn A", ResidenceType.TEMPORARY, ResidentStatus.ACTIVE, LocalDate.of(2026, 1, 1)
        );
        residenceTestData.tempResidence(
                fixture.residentId(), LocalDate.of(2026, 1, 1), LocalDate.of(2026, 6, 30)
        );

        String body = """
                {
                  "residentId": %d,
                  "fromDate": "2026-07-01",
                  "toDate": "2026-12-31",
                  "reason": "  Gia hạn  "
                }
                """.formatted(fixture.residentId());

        mockMvc.perform(post("/api/temp-residences")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(notNullValue()))
                .andExpect(jsonPath("$.residentId").value(fixture.residentId()))
                .andExpect(jsonPath("$.residentFullName").value("Trần Văn A"))
                .andExpect(jsonPath("$.householdId").value(fixture.householdId()))
                .andExpect(jsonPath("$.apartmentCode").value("1203"))
                .andExpect(jsonPath("$.fromDate").value("2026-07-01"))
                .andExpect(jsonPath("$.toDate").value("2026-12-31"))
                .andExpect(jsonPath("$.reason").value("Gia hạn"));

        assertEquals(2, countTempResidences());
    }

    @Test
    void boundaryDayOverlapRejectedNextDayAccepted() throws Exception {
        ResidentFixture fixture = createResidentWithMoveIn(
                "1204", "Nguyễn Văn B", ResidenceType.TEMPORARY, ResidentStatus.ACTIVE, LocalDate.of(2025, 1, 1)
        );
        residenceTestData.tempResidence(
                fixture.residentId(), LocalDate.of(2026, 1, 1), LocalDate.of(2026, 6, 30)
        );

        // Touching end boundary (fromDate == existing toDate) -> 409
        String overlapEndBody = """
                {
                  "residentId": %d,
                  "fromDate": "2026-06-30",
                  "toDate": "2026-12-31",
                  "reason": "Chạm ngày cuối"
                }
                """.formatted(fixture.residentId());

        mockMvc.perform(post("/api/temp-residences")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(overlapEndBody))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"))
                .andExpect(jsonPath("$.message").value("Thời gian tạm trú trùng với lần đăng ký khác"));

        // Touching start boundary (toDate == existing fromDate) -> 409
        String overlapStartBody = """
                {
                  "residentId": %d,
                  "fromDate": "2025-11-01",
                  "toDate": "2026-01-01",
                  "reason": "Chạm ngày đầu"
                }
                """.formatted(fixture.residentId());

        mockMvc.perform(post("/api/temp-residences")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(overlapStartBody))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"))
                .andExpect(jsonPath("$.message").value("Thời gian tạm trú trùng với lần đăng ký khác"));

        assertEquals(1, countTempResidences());

        // Starting on existing toDate + 1 day -> 201
        String nextDayBody = """
                {
                  "residentId": %d,
                  "fromDate": "2026-07-01",
                  "toDate": "2026-12-31",
                  "reason": "Nối tiếp"
                }
                """.formatted(fixture.residentId());

        mockMvc.perform(post("/api/temp-residences")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(nextDayBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fromDate").value("2026-07-01"))
                .andExpect(jsonPath("$.toDate").value("2026-12-31"));

        assertEquals(2, countTempResidences());
    }

    @Test
    void permanentResidentRejected() throws Exception {
        ResidentFixture fixture = createResidentWithMoveIn(
                "1205", "Lê Văn C", ResidenceType.PERMANENT, ResidentStatus.ACTIVE, LocalDate.of(2026, 1, 1)
        );

        String body = """
                {
                  "residentId": %d,
                  "fromDate": "2026-07-01",
                  "toDate": "2026-12-31"
                }
                """.formatted(fixture.residentId());

        mockMvc.perform(post("/api/temp-residences")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("BUSINESS_RULE_VIOLATION"))
                .andExpect(jsonPath("$.message").value("Nhân khẩu thường trú không đăng ký tạm trú"));

        assertEquals(0, countTempResidences());
    }

    @Test
    void movedOutTemporaryResidentRejected() throws Exception {
        ResidentFixture movedOut = createResidentWithMoveIn(
                "1206", "Phạm Văn D", ResidenceType.TEMPORARY, ResidentStatus.MOVED_OUT, LocalDate.of(2026, 1, 1)
        );
        ResidentFixture deceased = createResidentWithMoveIn(
                "1207", "Phạm Văn E", ResidenceType.TEMPORARY, ResidentStatus.DECEASED, LocalDate.of(2026, 1, 1)
        );

        String movedOutBody = """
                {
                  "residentId": %d,
                  "fromDate": "2026-07-01",
                  "toDate": "2026-12-31"
                }
                """.formatted(movedOut.residentId());

        mockMvc.perform(post("/api/temp-residences")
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
                  "toDate": "2026-12-31"
                }
                """.formatted(deceased.residentId());

        mockMvc.perform(post("/api/temp-residences")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(deceasedBody))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("RESIDENT_INACTIVE"))
                .andExpect(jsonPath("$.message").value("Nhân khẩu không còn ở BlueMoon, không thể thay đổi"));

        assertEquals(0, countTempResidences());
    }

    @Test
    void fromDateBeforeLatestEntryRejected() throws Exception {
        ResidentFixture fixture = createResidentWithMoveIn(
                "1208", "Hoàng Thị F", ResidenceType.TEMPORARY, ResidentStatus.ACTIVE, LocalDate.of(2026, 3, 1)
        );

        // fromDate before latest MOVE_IN -> 422 INVALID_DATE_RANGE
        String beforeEntryBody = """
                {
                  "residentId": %d,
                  "fromDate": "2026-02-28",
                  "toDate": "2026-06-30"
                }
                """.formatted(fixture.residentId());

        mockMvc.perform(post("/api/temp-residences")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(beforeEntryBody))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_DATE_RANGE"))
                .andExpect(jsonPath("$.message").value("Thời hạn tạm trú không hợp lệ"));

        // toDate < fromDate -> 422 INVALID_DATE_RANGE
        String invertedRangeBody = """
                {
                  "residentId": %d,
                  "fromDate": "2026-05-10",
                  "toDate": "2026-05-09"
                }
                """.formatted(fixture.residentId());

        mockMvc.perform(post("/api/temp-residences")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invertedRangeBody))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_DATE_RANGE"))
                .andExpect(jsonPath("$.message").value("Thời hạn tạm trú không hợp lệ"));

        assertEquals(0, countTempResidences());

        // Future fromDate is allowed -> 201
        LocalDate futureFrom = LocalDate.now(clock).plusDays(30);
        LocalDate futureTo = futureFrom.plusDays(90);
        String futureBody = """
                {
                  "residentId": %d,
                  "fromDate": "%s",
                  "toDate": "%s",
                  "reason": "Gia hạn trước kỳ"
                }
                """.formatted(fixture.residentId(), futureFrom, futureTo);

        mockMvc.perform(post("/api/temp-residences")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(futureBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fromDate").value(futureFrom.toString()))
                .andExpect(jsonPath("$.toDate").value(futureTo.toString()));

        assertEquals(1, countTempResidences());
    }

    @Test
    void unknownResidentNotFoundAndValidationErrors() throws Exception {
        // Unknown residentId -> 404
        String unknownBody = """
                {
                  "residentId": 999999,
                  "fromDate": "2026-07-01",
                  "toDate": "2026-12-31"
                }
                """;

        mockMvc.perform(post("/api/temp-residences")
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

        mockMvc.perform(post("/api/temp-residences")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(missingToDateBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors", hasSize(1)))
                .andExpect(jsonPath("$.errors[0].field").value("toDate"))
                .andExpect(jsonPath("$.errors[0].message").value("Không được để trống"));

        // reason 256 chars -> 400
        String longReason = "a".repeat(256);
        String longReasonBody = """
                {
                  "residentId": 1,
                  "fromDate": "2026-07-01",
                  "toDate": "2026-12-31",
                  "reason": "%s"
                }
                """.formatted(longReason);

        mockMvc.perform(post("/api/temp-residences")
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
                  "toDate": "2026-12-31",
                  "status": "ACTIVE"
                }
                """;

        mockMvc.perform(post("/api/temp-residences")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(unknownPropertyBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void accountantCannotCreateAndCanList() throws Exception {
        ResidentFixture fixture = createResidentWithMoveIn(
                "1209", "Vũ Văn G", ResidenceType.TEMPORARY, ResidentStatus.ACTIVE, LocalDate.of(2026, 1, 1)
        );
        residenceTestData.tempResidence(
                fixture.residentId(), LocalDate.of(2026, 1, 1), LocalDate.of(2026, 6, 30)
        );

        String body = """
                {
                  "residentId": %d,
                  "fromDate": "2026-07-01",
                  "toDate": "2026-12-31"
                }
                """.formatted(fixture.residentId());

        // Unauthenticated -> 401
        mockMvc.perform(post("/api/temp-residences")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/temp-residences"))
                .andExpect(status().isUnauthorized());

        // ACCOUNTANT POST -> 403
        mockMvc.perform(post("/api/temp-residences")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden());

        // ACCOUNTANT GET -> 200
        mockMvc.perform(get("/api/temp-residences")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)));

        // ADMIN POST -> 201
        mockMvc.perform(post("/api/temp-residences")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated());
    }

    @Test
    void listFiltersAndSorts() throws Exception {
        LocalDate today = LocalDate.now(clock);

        ResidentFixture r1 = createResidentWithMoveIn(
                "1301", "Trần Văn Một", ResidenceType.TEMPORARY, ResidentStatus.ACTIVE, today.minusMonths(12)
        );
        ResidentFixture r2 = createResidentWithMoveIn(
                "1302", "Lê Thị Hai", ResidenceType.TEMPORARY, ResidentStatus.ACTIVE, today.minusMonths(12)
        );
        ResidentFixture rMovedOut = createResidentWithMoveIn(
                "1303", "Phạm Văn Đã Đi", ResidenceType.TEMPORARY, ResidentStatus.MOVED_OUT, today.minusMonths(12)
        );

        long tr1Past = residenceTestData.tempResidence(
                r1.residentId(), today.minusDays(60), today.minusDays(30)
        );
        long tr1Current = residenceTestData.tempResidence(
                r1.residentId(), today.minusDays(10), today.plusDays(20)
        );
        // Same fromDate as tr1Current, inserted later -> higher id, must appear before tr1Current under default sort
        long tr2CurrentSameFrom = residenceTestData.tempResidence(
                r2.residentId(), today.minusDays(10), today.plusDays(5)
        );
        long trMovedOutCovering = residenceTestData.tempResidence(
                rMovedOut.residentId(), today.minusDays(20), today.plusDays(30)
        );
        long tr1Future = residenceTestData.tempResidence(
                r1.residentId(), today.plusDays(30), today.plusDays(90)
        );

        // Default sort: fromDate,desc then id,desc
        mockMvc.perform(get("/api/temp-residences")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.content[*].id", contains(
                        (int) tr1Future,
                        (int) tr2CurrentSameFrom,
                        (int) tr1Current,
                        (int) trMovedOutCovering,
                        (int) tr1Past
                )))
                .andExpect(jsonPath("$.content[0].residentFullName").value("Trần Văn Một"))
                .andExpect(jsonPath("$.content[0].householdId").value(r1.householdId()))
                .andExpect(jsonPath("$.content[0].apartmentCode").value("1301"));

        // Filter by residentId
        mockMvc.perform(get("/api/temp-residences")
                        .param("residentId", String.valueOf(r1.residentId()))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id", contains((int) tr1Future, (int) tr1Current, (int) tr1Past)));

        // Filter by householdId
        mockMvc.perform(get("/api/temp-residences")
                        .param("householdId", String.valueOf(r2.householdId()))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id", contains((int) tr2CurrentSameFrom)));

        // Filter by current=true (uses Clock's today; excludes past, future, and MOVED_OUT)
        mockMvc.perform(get("/api/temp-residences")
                        .param("current", "true")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id", contains((int) tr2CurrentSameFrom, (int) tr1Current)));

        // current=false returns all
        mockMvc.perform(get("/api/temp-residences")
                        .param("current", "false")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(5));

        // Sort by toDate,asc
        mockMvc.perform(get("/api/temp-residences")
                        .param("sort", "toDate,asc")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id", contains(
                        (int) tr1Past,
                        (int) tr2CurrentSameFrom,
                        (int) tr1Current,
                        (int) trMovedOutCovering,
                        (int) tr1Future
                )));

        // Disallowed sort field -> 400
        mockMvc.perform(get("/api/temp-residences")
                        .param("sort", "reason")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value("Dữ liệu không hợp lệ"));

        // ignorecase on date sort field -> 400
        mockMvc.perform(get("/api/temp-residences")
                        .param("sort", "fromDate,desc,ignorecase")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }
}
