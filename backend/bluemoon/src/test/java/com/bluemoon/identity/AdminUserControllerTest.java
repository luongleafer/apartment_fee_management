package com.bluemoon.identity;

import com.bluemoon.identity.entity.AccountStatus;
import com.bluemoon.identity.entity.Role;
import com.bluemoon.identity.entity.UserAccount;
import com.bluemoon.identity.repository.UserAccountRepository;
import com.bluemoon.support.TestUsers;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminUserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TestUsers testUsers;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private ObjectMapper objectMapper;

    private UserAccount admin;
    private String adminToken;

    @BeforeEach
    void setUp() {
        testUsers.deleteAll();
        admin = testUsers.create("admin1", Role.ADMIN, AccountStatus.ACTIVE, false);
        adminToken = testUsers.tokenFor(admin);
    }

    @Test
    void listReturnsPageWithoutPasswordHash() throws Exception {
        testUsers.create("ketoan01", Role.ACCOUNTANT, AccountStatus.ACTIVE, false);
        testUsers.create("canbo01", Role.STAFF, AccountStatus.LOCKED, false);

        mockMvc.perform(get("/api/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(3)))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.content[0].status", notNullValue()))
                .andExpect(jsonPath("$.content[0].createdAt", matchesPattern("^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}$")))
                .andExpect(content().string(not(containsString("passwordHash"))));
    }

    @Test
    void listFiltersByKeywordRoleAndStatus() throws Exception {
        UserAccount accountant = testUsers.create("ketoan01", Role.ACCOUNTANT, AccountStatus.ACTIVE, false);
        accountant.setFullName("Nguyễn Văn A");
        userAccountRepository.save(accountant);

        testUsers.create("canbo01", Role.STAFF, AccountStatus.LOCKED, false);

        mockMvc.perform(get("/api/admin/users")
                        .param("keyword", "VĂN a")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].username").value("ketoan01"));

        mockMvc.perform(get("/api/admin/users")
                        .param("role", "STAFF")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].username").value("canbo01"));

        mockMvc.perform(get("/api/admin/users")
                        .param("status", "LOCKED")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].username").value("canbo01"));
    }

    @Test
    void listKeywordTreatsWildcardsLiterally() throws Exception {
        testUsers.create("ke_toan", Role.ACCOUNTANT, AccountStatus.ACTIVE, false);
        testUsers.create("kextoan", Role.ACCOUNTANT, AccountStatus.ACTIVE, false);

        mockMvc.perform(get("/api/admin/users")
                        .param("keyword", "ke_toan")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].username").value("ke_toan"));

        mockMvc.perform(get("/api/admin/users")
                        .param("keyword", "%")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.totalElements").value(0));

        mockMvc.perform(get("/api/admin/users")
                        .param("keyword", "\\")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void listDefaultsToNewestFirst() throws Exception {
        LocalDateTime base = LocalDateTime.of(2026, 12, 10, 9, 0, 0);
        admin.setCreatedAt(base);
        userAccountRepository.save(admin);

        UserAccount older = testUsers.create("older01", Role.STAFF, AccountStatus.ACTIVE, false);
        older.setCreatedAt(base.minusDays(2));
        userAccountRepository.save(older);

        UserAccount newest = testUsers.create("newest01", Role.ACCOUNTANT, AccountStatus.ACTIVE, false);
        newest.setCreatedAt(base.plusDays(1));
        userAccountRepository.save(newest);

        mockMvc.perform(get("/api/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(3)))
                .andExpect(jsonPath("$.content[0].username").value("newest01"))
                .andExpect(jsonPath("$.content[1].username").value("admin1"))
                .andExpect(jsonPath("$.content[2].username").value("older01"));
    }

    @Test
    void listPagesAreStableWhenCreatedAtTies() throws Exception {
        LocalDateTime sameTime = LocalDateTime.of(2026, 12, 10, 9, 0, 0);
        admin.setCreatedAt(sameTime);
        userAccountRepository.save(admin);

        UserAccount u2 = testUsers.create("tie02", Role.STAFF, AccountStatus.ACTIVE, false);
        u2.setCreatedAt(sameTime);
        userAccountRepository.save(u2);

        UserAccount u3 = testUsers.create("tie03", Role.ACCOUNTANT, AccountStatus.ACTIVE, false);
        u3.setCreatedAt(sameTime);
        userAccountRepository.save(u3);

        Set<Long> returnedIds = new HashSet<>();
        for (int page = 0; page < 3; page++) {
            MvcResult result = mockMvc.perform(get("/api/admin/users")
                            .param("size", "1")
                            .param("page", String.valueOf(page))
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content", hasSize(1)))
                    .andExpect(jsonPath("$.totalElements").value(3))
                    .andExpect(jsonPath("$.totalPages").value(3))
                    .andReturn();

            long id = objectMapper.readTree(result.getResponse().getContentAsString())
                    .get("content")
                    .get(0)
                    .get("id")
                    .asLong();
            returnedIds.add(id);
        }

        assertEquals(Set.of(admin.getId(), u2.getId(), u3.getId()), returnedIds);
    }

    @Test
    void listRejectsUnknownSort() throws Exception {
        mockMvc.perform(get("/api/admin/users")
                        .param("sort", "foo")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.status").doesNotExist());

        mockMvc.perform(get("/api/admin/users")
                        .param("sort", "passwordHash,asc")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.status").doesNotExist());
    }

    @Test
    void getReturnsAccount() throws Exception {
        UserAccount accountant = testUsers.create("ketoan01", Role.ACCOUNTANT, AccountStatus.ACTIVE, false);
        accountant.setFullName("Nguyễn Văn A");
        accountant.setEmail("a@example.com");
        accountant.setPhone("0912345678");
        accountant.setLastLoginAt(LocalDateTime.of(2026, 12, 8, 9, 30, 0));
        accountant.setCreatedAt(LocalDateTime.of(2026, 12, 1, 8, 0, 0));
        accountant = userAccountRepository.save(accountant);

        mockMvc.perform(get("/api/admin/users/{id}", accountant.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(accountant.getId()))
                .andExpect(jsonPath("$.username").value("ketoan01"))
                .andExpect(jsonPath("$.fullName").value("Nguyễn Văn A"))
                .andExpect(jsonPath("$.email").value("a@example.com"))
                .andExpect(jsonPath("$.phone").value("0912345678"))
                .andExpect(jsonPath("$.role").value("ACCOUNTANT"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.lastLoginAt").value("2026-12-08T09:30:00"))
                .andExpect(jsonPath("$.createdAt").value("2026-12-01T08:00:00"))
                .andExpect(content().string(not(containsString("passwordHash"))));
    }

    @Test
    void getUnknownIdReturns404() throws Exception {
        mockMvc.perform(get("/api/admin/users/{id}", 999999L)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Không tìm thấy tài khoản"))
                .andExpect(jsonPath("$.status").doesNotExist());
    }

    @Test
    void nonAdminGets403() throws Exception {
        UserAccount accountant = testUsers.create("ketoan01", Role.ACCOUNTANT, AccountStatus.ACTIVE, false);
        UserAccount staff = testUsers.create("canbo01", Role.STAFF, AccountStatus.ACTIVE, false);

        mockMvc.perform(get("/api/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + testUsers.tokenFor(accountant)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mockMvc.perform(get("/api/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + testUsers.tokenFor(staff)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mockMvc.perform(get("/api/admin/users/{id}", admin.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + testUsers.tokenFor(staff)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }
}
