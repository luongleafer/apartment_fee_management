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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ResidenceReadControllerTest {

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
    private UserAccount admin;
    private String staffToken;
    private String accountantToken;

    @BeforeEach
    void setUp() {
        residenceTestData.clean();
        userAccountRepository.deleteAll();
        staff = testUsers.create("staff_res", Role.STAFF, AccountStatus.ACTIVE, false);
        admin = testUsers.create("admin_res", Role.ADMIN, AccountStatus.ACTIVE, false);
        UserAccount accountant = testUsers.create("acc_res", Role.ACCOUNTANT, AccountStatus.ACTIVE, false);
        staffToken = testUsers.tokenFor(staff);
        accountantToken = testUsers.tokenFor(accountant);
    }

    @AfterEach
    void tearDown() {
        residenceTestData.clean();
    }

    @Test
    void listHouseholdsDefaultSortAndHeadSummary() throws Exception {
        long apt702 = residenceTestData.apartment("702");
        long apt601 = residenceTestData.apartment("601");
        long h702 = residenceTestData.household(apt702, LocalDate.of(2026, 2, 1), null);
        long h601 = residenceTestData.household(apt601, LocalDate.of(2026, 1, 1), null);

        long head702 = residenceTestData.resident(
                h702, "Trần Văn B", LocalDate.of(1982, 5, 10), Gender.MALE,
                "001082000001", RelationToHead.HEAD, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );
        long head601 = residenceTestData.resident(
                h601, "Nguyễn Văn A", LocalDate.of(1985, 3, 2), Gender.MALE,
                "001085000001", RelationToHead.HEAD, ResidenceType.TEMPORARY, ResidentStatus.ACTIVE
        );
        residenceTestData.resident(
                h601, "Lê Thị C", LocalDate.of(1987, 4, 15), Gender.FEMALE,
                "001087000002", RelationToHead.SPOUSE, ResidenceType.TEMPORARY, ResidentStatus.ACTIVE
        );
        // Inactive members must not be counted in activeMemberCount
        residenceTestData.resident(
                h601, "Nguyễn Văn Đã Đi", LocalDate.of(2005, 6, 1), Gender.MALE,
                "001005000003", RelationToHead.CHILD, ResidenceType.PERMANENT, ResidentStatus.MOVED_OUT
        );
        residenceTestData.resident(
                h601, "Nguyễn Văn Đã Mất", LocalDate.of(1950, 1, 1), Gender.MALE,
                "001050000004", RelationToHead.PARENT, ResidenceType.PERMANENT, ResidentStatus.DECEASED
        );

        mockMvc.perform(get("/api/households")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.content[0].id").value(h601))
                .andExpect(jsonPath("$.content[0].apartmentId").value(apt601))
                .andExpect(jsonPath("$.content[0].apartmentCode").value("601"))
                .andExpect(jsonPath("$.content[0].moveInDate").value("2026-01-01"))
                .andExpect(jsonPath("$.content[0].moveOutDate").value(nullValue()))
                .andExpect(jsonPath("$.content[0].head.id").value(head601))
                .andExpect(jsonPath("$.content[0].head.fullName").value("Nguyễn Văn A"))
                .andExpect(jsonPath("$.content[0].activeMemberCount").value(2))
                .andExpect(jsonPath("$.content[1].id").value(h702))
                .andExpect(jsonPath("$.content[1].apartmentId").value(apt702))
                .andExpect(jsonPath("$.content[1].apartmentCode").value("702"))
                .andExpect(jsonPath("$.content[1].head.id").value(head702))
                .andExpect(jsonPath("$.content[1].head.fullName").value("Trần Văn B"))
                .andExpect(jsonPath("$.content[1].activeMemberCount").value(1));
    }

    @Test
    void householdDetailMembersOrderedHeadFirst() throws Exception {
        long apt = residenceTestData.apartment("1203");
        long householdId = residenceTestData.household(apt, LocalDate.of(2026, 12, 10), null);

        // Insert older parent first, younger head later, two children with same DOB to verify id tie-break
        long parent = residenceTestData.resident(
                householdId, "Cụ Ông", LocalDate.of(1955, 1, 1), Gender.MALE,
                "001055000001", RelationToHead.PARENT, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );
        long twin1 = residenceTestData.resident(
                householdId, "Con Sinh Đôi 1", LocalDate.of(2015, 7, 1), Gender.MALE,
                null, RelationToHead.CHILD, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );
        long twin2 = residenceTestData.resident(
                householdId, "Con Sinh Đôi 2", LocalDate.of(2015, 7, 1), Gender.FEMALE,
                null, RelationToHead.CHILD, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );
        long head = residenceTestData.resident(
                householdId, "Trần Văn A", LocalDate.of(1985, 3, 2), Gender.MALE,
                "001085000001", RelationToHead.HEAD, ResidenceType.TEMPORARY, ResidentStatus.ACTIVE
        );
        // Inactive member must not appear in members
        residenceTestData.resident(
                householdId, "Đã Chuyển Đi", LocalDate.of(1980, 1, 1), Gender.FEMALE,
                "001080000001", RelationToHead.SPOUSE, ResidenceType.PERMANENT, ResidentStatus.MOVED_OUT
        );

        mockMvc.perform(get("/api/households/{id}", householdId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(householdId))
                .andExpect(jsonPath("$.apartmentId").value(apt))
                .andExpect(jsonPath("$.apartmentCode").value("1203"))
                .andExpect(jsonPath("$.moveInDate").value("2026-12-10"))
                .andExpect(jsonPath("$.moveOutDate").value(nullValue()))
                .andExpect(jsonPath("$.head.id").value(head))
                .andExpect(jsonPath("$.head.fullName").value("Trần Văn A"))
                .andExpect(jsonPath("$.activeMemberCount").value(4))
                .andExpect(jsonPath("$.members", hasSize(4)))
                .andExpect(jsonPath("$.members[*].id", contains((int) head, (int) parent, (int) twin1, (int) twin2)))
                .andExpect(jsonPath("$.members[0].householdId").value(householdId))
                .andExpect(jsonPath("$.members[0].apartmentCode").value("1203"))
                .andExpect(jsonPath("$.members[0].relationToHead").value("HEAD"))
                .andExpect(jsonPath("$.members[0].residenceType").value("TEMPORARY"))
                .andExpect(jsonPath("$.members[0].status").value("ACTIVE"));
    }

    @Test
    void endedHouseholdHasNullHeadAndNoMembers() throws Exception {
        long apt = residenceTestData.apartment("505");
        long endedId = residenceTestData.household(apt, LocalDate.of(2025, 1, 1), LocalDate.of(2025, 12, 31));
        residenceTestData.resident(
                endedId, "Chủ Cũ", LocalDate.of(1980, 1, 1), Gender.MALE,
                "001080000055", RelationToHead.HEAD, ResidenceType.PERMANENT, ResidentStatus.MOVED_OUT
        );

        mockMvc.perform(get("/api/households/{id}", endedId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(endedId))
                .andExpect(jsonPath("$.moveOutDate").value("2025-12-31"))
                .andExpect(jsonPath("$.head").value(nullValue()))
                .andExpect(jsonPath("$.activeMemberCount").value(0))
                .andExpect(jsonPath("$.members", hasSize(0)));
    }

    @Test
    void listHouseholdsActiveFalseReturnsEndedOnly() throws Exception {
        long apt1 = residenceTestData.apartment("301");
        long apt2 = residenceTestData.apartment("302");
        long activeId = residenceTestData.household(apt1, LocalDate.of(2026, 1, 1), null);
        long endedId = residenceTestData.household(apt2, LocalDate.of(2025, 1, 1), LocalDate.of(2025, 6, 30));

        residenceTestData.resident(
                activeId, "Chủ Đang Ở", LocalDate.of(1988, 1, 1), Gender.MALE,
                "001088000301", RelationToHead.HEAD, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );
        residenceTestData.resident(
                endedId, "Chủ Đã Đi", LocalDate.of(1988, 1, 1), Gender.FEMALE,
                "001088000302", RelationToHead.HEAD, ResidenceType.PERMANENT, ResidentStatus.MOVED_OUT
        );

        mockMvc.perform(get("/api/households")
                        .param("active", "false")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(endedId))
                .andExpect(jsonPath("$.content[0].head").value(nullValue()))
                .andExpect(jsonPath("$.content[0].activeMemberCount").value(0));

        mockMvc.perform(get("/api/households")
                        .param("active", "true")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(activeId));

        mockMvc.perform(get("/api/households")
                        .param("apartmentId", String.valueOf(apt2))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(endedId));
    }

    @Test
    void listHouseholdsEndedHouseholdForcesNullHeadAndZeroActiveCount() throws Exception {
        long apt1 = residenceTestData.apartment("303");
        long apt2 = residenceTestData.apartment("304");
        long activeId = residenceTestData.household(apt1, LocalDate.of(2026, 1, 1), null);
        long endedId = residenceTestData.household(apt2, LocalDate.of(2025, 1, 1), LocalDate.of(2025, 6, 30));

        long activeHeadId = residenceTestData.resident(
                activeId, "Chủ Đang Ở", LocalDate.of(1988, 1, 1), Gender.MALE,
                "001088000303", RelationToHead.HEAD, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );
        // Even if an ended household had an ACTIVE row in DB, list() must force head=null and activeMemberCount=0 like get().
        residenceTestData.resident(
                endedId, "Chủ Cũ Còn Active", LocalDate.of(1988, 1, 1), Gender.FEMALE,
                "001088000304", RelationToHead.HEAD, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );

        mockMvc.perform(get("/api/households")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].id").value(activeId))
                .andExpect(jsonPath("$.content[0].head.id").value(activeHeadId))
                .andExpect(jsonPath("$.content[0].activeMemberCount").value(1))
                .andExpect(jsonPath("$.content[1].id").value(endedId))
                .andExpect(jsonPath("$.content[1].moveOutDate").value("2025-06-30"))
                .andExpect(jsonPath("$.content[1].head").value(nullValue()))
                .andExpect(jsonPath("$.content[1].activeMemberCount").value(0));
    }

    @Test
    void householdsUnknownSortFieldIs400() throws Exception {
        long apt1 = residenceTestData.apartment("201");
        long apt2 = residenceTestData.apartment("202");
        residenceTestData.household(apt1, LocalDate.of(2026, 2, 1), null);
        residenceTestData.household(apt2, LocalDate.of(2026, 1, 1), null);

        mockMvc.perform(get("/api/households")
                        .param("sort", "unknownField")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value("Dữ liệu không hợp lệ"));

        mockMvc.perform(get("/api/households")
                        .param("sort", "id")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        mockMvc.perform(get("/api/households")
                        .param("sort", "moveInDate,asc,ignorecase")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        mockMvc.perform(get("/api/households")
                        .param("sort", "moveInDate,asc")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].apartmentCode", contains("202", "201")));

        mockMvc.perform(get("/api/households")
                        .param("sort", "apartmentCode,desc,ignorecase")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].apartmentCode", contains("202", "201")));
    }

    @Test
    void listResidentsFiltersByStatusAndResidenceType() throws Exception {
        long apt1 = residenceTestData.apartment("401");
        long apt2 = residenceTestData.apartment("402");
        long h1 = residenceTestData.household(apt1, LocalDate.of(2026, 1, 1), null);
        long h2 = residenceTestData.household(apt2, LocalDate.of(2026, 1, 1), null);

        long r1 = residenceTestData.resident(
                h1, "An Permanent", LocalDate.of(1990, 1, 1), Gender.MALE,
                "001090000401", RelationToHead.HEAD, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );
        long r2 = residenceTestData.resident(
                h2, "Bình Temporary", LocalDate.of(1992, 2, 2), Gender.FEMALE,
                "001092000402", RelationToHead.HEAD, ResidenceType.TEMPORARY, ResidentStatus.ACTIVE
        );
        residenceTestData.resident(
                h2, "Cường MovedOut", LocalDate.of(1988, 3, 3), Gender.MALE,
                "001088000403", RelationToHead.CHILD, ResidenceType.TEMPORARY, ResidentStatus.MOVED_OUT
        );

        mockMvc.perform(get("/api/residents")
                        .param("status", "ACTIVE")
                        .param("residenceType", "TEMPORARY")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(r2))
                .andExpect(jsonPath("$.content[0].householdId").value(h2))
                .andExpect(jsonPath("$.content[0].apartmentCode").value("402"))
                .andExpect(jsonPath("$.content[0].fullName").value("Bình Temporary"))
                .andExpect(jsonPath("$.content[0].dateOfBirth").value("1992-02-02"))
                .andExpect(jsonPath("$.content[0].gender").value("FEMALE"))
                .andExpect(jsonPath("$.content[0].idNumber").value("001092000402"))
                .andExpect(jsonPath("$.content[0].relationToHead").value("HEAD"))
                .andExpect(jsonPath("$.content[0].residenceType").value("TEMPORARY"))
                .andExpect(jsonPath("$.content[0].status").value("ACTIVE"));

        mockMvc.perform(get("/api/residents")
                        .param("householdId", String.valueOf(h1))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(r1));

        mockMvc.perform(get("/api/residents")
                        .param("apartmentId", String.valueOf(apt2))
                        .param("sort", "dateOfBirth,asc")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].fullName", contains("Cường MovedOut", "Bình Temporary")));

        mockMvc.perform(get("/api/residents")
                        .param("sort", "dateOfBirth,asc,ignorecase")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        mockMvc.perform(get("/api/residents/{id}", r1)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(r1))
                .andExpect(jsonPath("$.apartmentCode").value("401"))
                .andExpect(jsonPath("$.fullName").value("An Permanent"));
    }

    @Test
    void residentsKeywordMatchesIdNumber() throws Exception {
        long apt = residenceTestData.apartment("801");
        long h = residenceTestData.household(apt, LocalDate.of(2026, 1, 1), null);
        long r1 = residenceTestData.resident(
                h, "Nguyễn Văn A", LocalDate.of(1985, 3, 2), Gender.MALE,
                "001085000001", RelationToHead.HEAD, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );
        residenceTestData.resident(
                h, "Trần Thị B", LocalDate.of(1990, 4, 5), Gender.FEMALE,
                "079090000002", RelationToHead.SPOUSE, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );

        mockMvc.perform(get("/api/residents")
                        .param("keyword", "001085")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(r1));
    }

    @Test
    void keywordWildcardsAreLiteral() throws Exception {
        long apt1 = residenceTestData.apartment("A-1");
        long apt2 = residenceTestData.apartment("A-2");
        long apt3 = residenceTestData.apartment("A-3");
        long apt4 = residenceTestData.apartment("A-4");
        long h1 = residenceTestData.household(apt1, LocalDate.of(2026, 1, 1), null);
        long h2 = residenceTestData.household(apt2, LocalDate.of(2026, 1, 1), null);
        long h3 = residenceTestData.household(apt3, LocalDate.of(2026, 1, 1), null);
        long h4 = residenceTestData.household(apt4, LocalDate.of(2026, 1, 1), null);

        residenceTestData.resident(
                h1, "A_B", LocalDate.of(1990, 1, 1), Gender.MALE,
                "001090000011", RelationToHead.HEAD, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );
        residenceTestData.resident(
                h2, "AxB", LocalDate.of(1990, 1, 2), Gender.MALE,
                "001090000012", RelationToHead.HEAD, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );
        residenceTestData.resident(
                h3, "A%B", LocalDate.of(1990, 1, 3), Gender.MALE,
                "001090000013", RelationToHead.HEAD, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );
        residenceTestData.resident(
                h4, "A\\B", LocalDate.of(1990, 1, 4), Gender.MALE,
                "001090000014", RelationToHead.HEAD, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );

        // /residents: _, %, \ must match literally
        mockMvc.perform(get("/api/residents")
                        .param("keyword", "_")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].fullName").value("A_B"));

        mockMvc.perform(get("/api/residents")
                        .param("keyword", "%")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].fullName").value("A%B"));

        mockMvc.perform(get("/api/residents")
                        .param("keyword", "\\")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].fullName").value("A\\B"));

        // /households: _, %, \ must match literally (via head fullName)
        mockMvc.perform(get("/api/households")
                        .param("keyword", "_")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].apartmentCode").value("A-1"));

        mockMvc.perform(get("/api/households")
                        .param("keyword", "%")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].apartmentCode").value("A-3"));

        mockMvc.perform(get("/api/households")
                        .param("keyword", "\\")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].apartmentCode").value("A-4"));
    }

    @Test
    void changesOrderedByDateDescThenIdDesc() throws Exception {
        long apt1 = residenceTestData.apartment("901");
        long apt2 = residenceTestData.apartment("902");
        long h1 = residenceTestData.household(apt1, LocalDate.of(2026, 1, 1), null);
        long h2 = residenceTestData.household(apt2, LocalDate.of(2026, 1, 1), null);

        long residentId = residenceTestData.resident(
                h2, "Trần Văn A", LocalDate.of(1985, 3, 2), Gender.MALE,
                "001085000901", RelationToHead.CHILD_IN_LAW, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );
        long otherHeadId = residenceTestData.resident(
                h1, "Vợ A", LocalDate.of(1987, 3, 2), Gender.FEMALE,
                "001087000902", RelationToHead.HEAD, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );

        long moveInId = residenceTestData.change(
                residentId, ResidenceChangeType.MOVE_IN, h1, null, null,
                RelationToHead.HEAD, LocalDate.of(2026, 1, 1), staff.getId()
        );
        long transferEarlierId = residenceTestData.change(
                residentId, ResidenceChangeType.TRANSFER, h2, h1, null,
                RelationToHead.CHILD_IN_LAW, LocalDate.of(2026, 2, 10), staff.getId()
        );
        long moveOutSameDayLaterId = residenceTestData.change(
                residentId, ResidenceChangeType.MOVE_OUT, h2, null, null,
                null, LocalDate.of(2026, 2, 10), staff.getId()
        );
        // Row where residentId is previous_head_id (not resident_id) must NOT be returned
        residenceTestData.change(
                otherHeadId, ResidenceChangeType.HEAD_CHANGE, h1, null, residentId,
                null, LocalDate.of(2026, 2, 10), staff.getId()
        );

        // Mark moveInId as corrected by admin to verify correctedBy and originalChangeDate
        jdbcTemplate.update(
                """
                        UPDATE residence_change
                        SET original_change_date = ?, corrected_at = ?, corrected_by = ?, note = ?
                        WHERE id = ?
                        """,
                Date.valueOf(LocalDate.of(2026, 1, 2)),
                Timestamp.valueOf(LocalDateTime.of(2026, 12, 14, 10, 15, 0)),
                admin.getId(),
                "Sửa ngày nhập nhầm",
                moveInId
        );

        mockMvc.perform(get("/api/residents/{id}/changes", residentId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[*].id", contains(
                        (int) moveOutSameDayLaterId,
                        (int) transferEarlierId,
                        (int) moveInId
                )))
                .andExpect(jsonPath("$[0].type").value("MOVE_OUT"))
                .andExpect(jsonPath("$[0].residentId").value(residentId))
                .andExpect(jsonPath("$[0].householdId").value(h2))
                .andExpect(jsonPath("$[0].fromHouseholdId").value(nullValue()))
                .andExpect(jsonPath("$[0].previousHeadId").value(nullValue()))
                .andExpect(jsonPath("$[0].relationToHead").value(nullValue()))
                .andExpect(jsonPath("$[0].changeDate").value("2026-02-10"))
                .andExpect(jsonPath("$[0].recordedBy.id").value(staff.getId()))
                .andExpect(jsonPath("$[0].recordedBy.fullName").value("User staff_res"))
                .andExpect(jsonPath("$[0].createdAt").value(notNullValue()))
                .andExpect(jsonPath("$[0].originalChangeDate").value(nullValue()))
                .andExpect(jsonPath("$[0].correctedAt").value(nullValue()))
                .andExpect(jsonPath("$[0].correctedBy").value(nullValue()))
                .andExpect(jsonPath("$[1].type").value("TRANSFER"))
                .andExpect(jsonPath("$[1].householdId").value(h2))
                .andExpect(jsonPath("$[1].fromHouseholdId").value(h1))
                .andExpect(jsonPath("$[1].relationToHead").value("CHILD_IN_LAW"))
                .andExpect(jsonPath("$[2].type").value("MOVE_IN"))
                .andExpect(jsonPath("$[2].note").value("Sửa ngày nhập nhầm"))
                .andExpect(jsonPath("$[2].originalChangeDate").value("2026-01-02"))
                .andExpect(jsonPath("$[2].correctedAt").value("2026-12-14T10:15:00"))
                .andExpect(jsonPath("$[2].correctedBy.id").value(admin.getId()))
                .andExpect(jsonPath("$[2].correctedBy.fullName").value("User admin_res"));
    }

    @Test
    void getMissingHouseholdIs404() throws Exception {
        mockMvc.perform(get("/api/households/{id}", 999999L)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Không tìm thấy hộ"));
    }

    @Test
    void getMissingResidentIs404() throws Exception {
        mockMvc.perform(get("/api/residents/{id}", 999999L)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Không tìm thấy nhân khẩu"));
    }

    @Test
    void changesOfMissingResidentIs404() throws Exception {
        mockMvc.perform(get("/api/residents/{id}/changes", 999999L)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Không tìm thấy nhân khẩu"));
    }

    @Test
    void readsAllowedForAccountantRole() throws Exception {
        long apt = residenceTestData.apartment("1001");
        long h = residenceTestData.household(apt, LocalDate.of(2026, 1, 1), null);
        long r = residenceTestData.resident(
                h, "Nhân Khẩu Test", LocalDate.of(1990, 1, 1), Gender.MALE,
                "001090001001", RelationToHead.HEAD, ResidenceType.PERMANENT, ResidentStatus.ACTIVE
        );
        residenceTestData.change(
                r, ResidenceChangeType.MOVE_IN, h, null, null,
                RelationToHead.HEAD, LocalDate.of(2026, 1, 1), staff.getId()
        );

        // Unauthenticated requests are 401
        mockMvc.perform(get("/api/households")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/households/{id}", h)).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/residents")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/residents/{id}", r)).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/residents/{id}/changes", r)).andExpect(status().isUnauthorized());

        // ACCOUNTANT can read all 5 endpoints
        mockMvc.perform(get("/api/households")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)));

        mockMvc.perform(get("/api/households/{id}", h)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(h));

        mockMvc.perform(get("/api/residents")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)));

        mockMvc.perform(get("/api/residents/{id}", r)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(r));

        mockMvc.perform(get("/api/residents/{id}/changes", r)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
    }
}
