package com.bluemoon.identity;

import com.bluemoon.identity.dto.CreateUserRequest;
import com.bluemoon.identity.dto.CreatedUserResponse;
import com.bluemoon.identity.dto.ResetPasswordRequest;
import com.bluemoon.identity.dto.TemporaryPasswordResponse;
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

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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

    @Autowired
    private PasswordEncoder passwordEncoder;

    private static final String TEMP_PASSWORD_PATTERN = "^[A-HJ-NP-Za-km-np-z2-9]{12}$";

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

        List<Long> returnedIds = new ArrayList<>();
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

        List<Long> expectedDescendingIds = Stream.of(admin.getId(), u2.getId(), u3.getId())
                .sorted(Comparator.reverseOrder())
                .toList();
        assertEquals(expectedDescendingIds, returnedIds);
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

    @Test
    void createReturns201WithGeneratedPassword() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "username", "ketoan01",
                "fullName", "Nguyễn Văn A",
                "email", "a@example.com",
                "phone", "0912345678",
                "role", "ACCOUNTANT"
        ));

        MvcResult result = mockMvc.perform(post("/api/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.username").value("ketoan01"))
                .andExpect(jsonPath("$.fullName").value("Nguyễn Văn A"))
                .andExpect(jsonPath("$.email").value("a@example.com"))
                .andExpect(jsonPath("$.phone").value("0912345678"))
                .andExpect(jsonPath("$.role").value("ACCOUNTANT"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$", hasKey("lastLoginAt")))
                .andExpect(jsonPath("$.lastLoginAt", nullValue()))
                .andExpect(jsonPath("$.createdAt", matchesPattern("^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}$")))
                .andExpect(jsonPath("$.temporaryPassword", matchesPattern(TEMP_PASSWORD_PATTERN)))
                .andExpect(jsonPath("$.user").doesNotExist())
                .andExpect(content().string(not(containsString("passwordHash"))))
                .andReturn();

        String generatedPassword = objectMapper.readTree(result.getResponse().getContentAsString())
                .get("temporaryPassword")
                .asText();

        UserAccount saved = userAccountRepository.findByUsername("ketoan01").orElseThrow();
        assertTrue(saved.isMustChangePassword());
        assertEquals(admin.getId(), saved.getCreatedBy());
        assertNotNull(saved.getCreatedAt());
        assertNotNull(saved.getPasswordChangedAt());
        assertTrue(passwordEncoder.matches(generatedPassword, saved.getPasswordHash()));
    }

    @Test
    void createWithTypedPasswordReturnsNull() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "username", "typed01",
                "fullName", "Trần Thị B",
                "role", "STAFF",
                "temporaryPassword", "Chosen123"
        ));

        mockMvc.perform(post("/api/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$", hasKey("temporaryPassword")))
                .andExpect(jsonPath("$.temporaryPassword", nullValue()));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"typed01\",\"password\":\"Chosen123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.mustChangePassword").value(true));
    }

    @Test
    void createPreservesSurroundingSpacesInTypedPassword() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "username", "spacedpw01",
                "fullName", "Lê Văn C",
                "role", "STAFF",
                "temporaryPassword", " Chosen123 "
        ));

        mockMvc.perform(post("/api/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$", hasKey("temporaryPassword")))
                .andExpect(jsonPath("$.temporaryPassword", nullValue()));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"spacedpw01\",\"password\":\" Chosen123 \"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.mustChangePassword").value(true));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"spacedpw01\",\"password\":\"Chosen123\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("BAD_CREDENTIALS"));
    }

    @Test
    void createGeneratesWhenPasswordBlank() throws Exception {
        String blankPasswordBody = objectMapper.writeValueAsString(Map.of(
                "username", "blankpw01",
                "fullName", "Blank Pw",
                "role", "STAFF",
                "temporaryPassword", "   "
        ));

        mockMvc.perform(post("/api/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(blankPasswordBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.temporaryPassword", matchesPattern(TEMP_PASSWORD_PATTERN)));

        Map<String, Object> nullPasswordMap = new LinkedHashMap<>();
        nullPasswordMap.put("username", "nullpw01");
        nullPasswordMap.put("fullName", "Null Pw");
        nullPasswordMap.put("role", "STAFF");
        nullPasswordMap.put("temporaryPassword", null);

        mockMvc.perform(post("/api/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(nullPasswordMap)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.temporaryPassword", matchesPattern(TEMP_PASSWORD_PATTERN)));
    }

    @Test
    void createRejectsWeakTypedPassword() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "username", "weakpw01",
                "fullName", "Weak Pw",
                "role", "STAFF",
                "temporaryPassword", "abcdefgh"
        ));

        mockMvc.perform(post("/api/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[?(@.field == 'temporaryPassword')].message",
                        hasItem("Mật khẩu tối thiểu 8 ký tự (tối đa 72 byte), gồm cả chữ và số")));
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void temporaryPasswordNeverListedOrLogged(CapturedOutput output) throws Exception {
        String genBody = objectMapper.writeValueAsString(Map.of(
                "username", "genuser01",
                "fullName", "Generated User",
                "role", "ACCOUNTANT"
        ));
        MvcResult genResult = mockMvc.perform(post("/api/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(genBody))
                .andExpect(status().isCreated())
                .andReturn();
        var genJson = objectMapper.readTree(genResult.getResponse().getContentAsString());
        long genId = genJson.get("id").asLong();
        String generatedPassword = genJson.get("temporaryPassword").asText();

        String typedPassword = "Chosen123";
        String typedBody = objectMapper.writeValueAsString(Map.of(
                "username", "typeduser01",
                "fullName", "Typed User",
                "role", "STAFF",
                "temporaryPassword", typedPassword
        ));
        MvcResult typedResult = mockMvc.perform(post("/api/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(typedBody))
                .andExpect(status().isCreated())
                .andReturn();
        long typedId = objectMapper.readTree(typedResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("temporaryPassword"))))
                .andExpect(content().string(not(containsString(generatedPassword))))
                .andExpect(content().string(not(containsString(typedPassword))));

        mockMvc.perform(get("/api/admin/users/{id}", genId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("temporaryPassword"))))
                .andExpect(content().string(not(containsString(generatedPassword))))
                .andExpect(content().string(not(containsString(typedPassword))));

        mockMvc.perform(get("/api/admin/users/{id}", typedId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("temporaryPassword"))))
                .andExpect(content().string(not(containsString(generatedPassword))))
                .andExpect(content().string(not(containsString(typedPassword))));

        String logs = output.getAll();
        assertTrue(logs.contains("ACCOUNT_CREATED"), "Audit log should contain ACCOUNT_CREATED");
        assertFalse(logs.contains(generatedPassword), "Logs must not contain generated temporary password");
        assertFalse(logs.contains(typedPassword), "Logs must not contain typed temporary password");
    }

    @Test
    void createdAccountLogsInAndMustChangePassword() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "username", "newlogin01",
                "fullName", "New Login",
                "role", "STAFF"
        ));

        MvcResult result = mockMvc.perform(post("/api/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        String generatedPassword = objectMapper.readTree(result.getResponse().getContentAsString())
                .get("temporaryPassword")
                .asText();

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "newlogin01",
                                "password", generatedPassword
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.mustChangePassword").value(true));
    }

    @Test
    void twoAccountsGetDifferentPasswords() throws Exception {
        MvcResult first = mockMvc.perform(post("/api/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "diffpw01",
                                "fullName", "Diff One",
                                "role", "STAFF"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();

        MvcResult second = mockMvc.perform(post("/api/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "diffpw02",
                                "fullName", "Diff Two",
                                "role", "STAFF"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();

        String pw1 = objectMapper.readTree(first.getResponse().getContentAsString()).get("temporaryPassword").asText();
        String pw2 = objectMapper.readTree(second.getResponse().getContentAsString()).get("temporaryPassword").asText();
        assertNotEquals(pw1, pw2);
    }

    @Test
    void createNormalizesInputBeforeValidation() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "username", " KeToan01 ",
                "fullName", " Nguyễn Văn A ",
                "email", " A@Example.com ",
                "phone", " 0912345678 ",
                "role", "ACCOUNTANT"
        ));

        mockMvc.perform(post("/api/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value("ketoan01"))
                .andExpect(jsonPath("$.fullName").value("Nguyễn Văn A"))
                .andExpect(jsonPath("$.email").value("a@example.com"))
                .andExpect(jsonPath("$.phone").value("0912345678"));

        UserAccount saved = userAccountRepository.findByUsername("ketoan01").orElseThrow();
        assertEquals("ketoan01", saved.getUsername());
        assertEquals("Nguyễn Văn A", saved.getFullName());
        assertEquals("a@example.com", saved.getEmail());
        assertEquals("0912345678", saved.getPhone());
    }

    @Test
    void createRejectsUsernameDifferingOnlyInCase() throws Exception {
        testUsers.create("ketoan01", Role.ACCOUNTANT, AccountStatus.ACTIVE, false);

        String body = objectMapper.writeValueAsString(Map.of(
                "username", "KETOAN01",
                "fullName", "Duplicate Case",
                "role", "ACCOUNTANT"
        ));

        mockMvc.perform(post("/api/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"))
                .andExpect(jsonPath("$.status").doesNotExist());
    }

    @Test
    void createRejectsDuplicateEmailIgnoringCase() throws Exception {
        UserAccount existing = testUsers.create("existing01", Role.ACCOUNTANT, AccountStatus.ACTIVE, false);
        existing.setEmail("a@example.com");
        userAccountRepository.save(existing);

        String body = objectMapper.writeValueAsString(Map.of(
                "username", "other01",
                "fullName", "Other User",
                "email", "A@EXAMPLE.COM",
                "role", "STAFF"
        ));

        mockMvc.perform(post("/api/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"))
                .andExpect(jsonPath("$.status").doesNotExist());
    }

    @Test
    void createAllowsTwoAccountsWithBlankEmailAndPhone() throws Exception {
        String firstBody = objectMapper.writeValueAsString(Map.of(
                "username", "noinfo01",
                "fullName", "No Info 1",
                "email", "",
                "phone", "   ",
                "role", "STAFF"
        ));
        String secondBody = objectMapper.writeValueAsString(Map.of(
                "username", "noinfo02",
                "fullName", "No Info 2",
                "email", "",
                "phone", "   ",
                "role", "STAFF"
        ));

        mockMvc.perform(post("/api/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(firstBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email", nullValue()))
                .andExpect(jsonPath("$.phone", nullValue()));

        mockMvc.perform(post("/api/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(secondBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email", nullValue()))
                .andExpect(jsonPath("$.phone", nullValue()));

        UserAccount first = userAccountRepository.findByUsername("noinfo01").orElseThrow();
        UserAccount second = userAccountRepository.findByUsername("noinfo02").orElseThrow();
        assertNull(first.getEmail());
        assertNull(first.getPhone());
        assertNull(second.getEmail());
        assertNull(second.getPhone());
    }

    @Test
    void createRejectsInvalidFields() throws Exception {
        Map<String, Object> invalidBody = new LinkedHashMap<>();
        invalidBody.put("username", "ab");
        invalidBody.put("fullName", "   ");
        invalidBody.put("email", "abc");
        invalidBody.put("phone", "12345");

        mockMvc.perform(post("/api/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidBody)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[*].field",
                        containsInAnyOrder("username", "fullName", "email", "phone", "role")))
                .andExpect(jsonPath("$.errors[?(@.field == 'username')].message",
                        hasItem("Tên đăng nhập 3–50 ký tự, chỉ gồm chữ không dấu, số, dấu chấm, gạch dưới, gạch ngang; bắt đầu và kết thúc bằng chữ hoặc số")))
                .andExpect(jsonPath("$.errors[?(@.field == 'fullName')].message",
                        hasItem("Không được để trống")))
                .andExpect(jsonPath("$.errors[?(@.field == 'email')].message",
                        hasItem("Email không đúng định dạng")))
                .andExpect(jsonPath("$.errors[?(@.field == 'phone')].message",
                        hasItem("Số điện thoại phải gồm 10 chữ số và bắt đầu bằng số 0")))
                .andExpect(jsonPath("$.errors[?(@.field == 'role')].message",
                        hasItem("Vui lòng chọn vai trò")))
                .andExpect(jsonPath("$.errors[*].message", everyItem(not(containsString("must")))));

        String leadingDotBody = objectMapper.writeValueAsString(Map.of(
                "username", ".admin",
                "fullName", "Valid Name",
                "role", "STAFF"
        ));

        mockMvc.perform(post("/api/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(leadingDotBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[?(@.field == 'username')].message",
                        hasItem("Tên đăng nhập 3–50 ký tự, chỉ gồm chữ không dấu, số, dấu chấm, gạch dưới, gạch ngang; bắt đầu và kết thúc bằng chữ hoặc số")))
                .andExpect(jsonPath("$.errors[*].message", everyItem(not(containsString("must")))));

        String blankUsernameBody = objectMapper.writeValueAsString(Map.of(
                "username", "   ",
                "fullName", "Valid Name",
                "role", "STAFF"
        ));

        mockMvc.perform(post("/api/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(blankUsernameBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors", hasSize(1)))
                .andExpect(jsonPath("$.errors[0].field").value("username"))
                .andExpect(jsonPath("$.errors[0].message").value("Không được để trống"));

        String blankFullNameBody = objectMapper.writeValueAsString(Map.of(
                "username", "validuser01",
                "fullName", "   ",
                "role", "STAFF"
        ));

        mockMvc.perform(post("/api/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(blankFullNameBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors", hasSize(1)))
                .andExpect(jsonPath("$.errors[0].field").value("fullName"))
                .andExpect(jsonPath("$.errors[0].message").value("Không được để trống"));
    }

    @Test
    void nonAdminCannotCreate() throws Exception {
        UserAccount staff = testUsers.create("canbo01", Role.STAFF, AccountStatus.ACTIVE, false);
        String body = objectMapper.writeValueAsString(Map.of(
                "username", "blocked01",
                "fullName", "Blocked User",
                "role", "STAFF"
        ));

        mockMvc.perform(post("/api/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + testUsers.tokenFor(staff))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void adminWithPendingPasswordChangeIsBlocked() throws Exception {
        UserAccount pendingAdmin = testUsers.create("pending_admin", Role.ADMIN, AccountStatus.ACTIVE, true);
        String body = objectMapper.writeValueAsString(Map.of(
                "username", "blocked02",
                "fullName", "Blocked User",
                "role", "STAFF"
        ));

        mockMvc.perform(post("/api/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + testUsers.tokenFor(pendingAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PASSWORD_CHANGE_REQUIRED"));
    }

    @Test
    void passwordDtosRedactToString() {
        String secret = "SecretPass99";
        CreateUserRequest request = new CreateUserRequest(
                "user01", "User One", "u@example.com", "0912345678", Role.STAFF, secret
        );
        CreatedUserResponse created = new CreatedUserResponse(
                1L, "user01", "User One", "u@example.com", "0912345678",
                Role.STAFF, AccountStatus.ACTIVE, null, LocalDateTime.of(2026, 12, 13, 9, 0, 0), secret
        );
        TemporaryPasswordResponse reset = new TemporaryPasswordResponse(secret);
        ResetPasswordRequest resetRequest = new ResetPasswordRequest(secret);

        assertTrue(request.toString().contains("temporaryPassword=[REDACTED]"));
        assertFalse(request.toString().contains(secret));
        assertTrue(created.toString().contains("temporaryPassword=[REDACTED]"));
        assertFalse(created.toString().contains(secret));
        assertTrue(reset.toString().contains("temporaryPassword=[REDACTED]"));
        assertFalse(reset.toString().contains(secret));
        assertTrue(resetRequest.toString().contains("temporaryPassword=[REDACTED]"));
        assertFalse(resetRequest.toString().contains(secret));
        assertNull(new ResetPasswordRequest("   ").temporaryPassword());
        assertEquals(" " + secret + " ", new ResetPasswordRequest(" " + secret + " ").temporaryPassword());
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void updateProfileChangesOnlyProfileFields(CapturedOutput output) throws Exception {
        UserAccount staff = testUsers.create("canbo01", Role.STAFF, AccountStatus.ACTIVE, false);
        String body = objectMapper.writeValueAsString(Map.of(
                "fullName", "  Trần Thị B  ",
                "email", "  B@Example.com  ",
                "phone", "  0987654321  "
        ));

        mockMvc.perform(put("/api/admin/users/{id}", staff.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(staff.getId()))
                .andExpect(jsonPath("$.username").value("canbo01"))
                .andExpect(jsonPath("$.fullName").value("Trần Thị B"))
                .andExpect(jsonPath("$.email").value("b@example.com"))
                .andExpect(jsonPath("$.phone").value("0987654321"))
                .andExpect(jsonPath("$.role").value("STAFF"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(content().string(not(containsString("passwordHash"))));

        UserAccount reloaded = userAccountRepository.findById(staff.getId()).orElseThrow();
        assertEquals("canbo01", reloaded.getUsername());
        assertEquals("Trần Thị B", reloaded.getFullName());
        assertEquals("b@example.com", reloaded.getEmail());
        assertEquals("0987654321", reloaded.getPhone());
        assertEquals(Role.STAFF, reloaded.getRole());
        assertEquals(AccountStatus.ACTIVE, reloaded.getStatus());

        String logs = output.getAll();
        assertTrue(
                logs.contains("ACCOUNT_PROFILE_UPDATED actorId=" + admin.getId()
                        + " targetId=" + staff.getId() + " targetUsername=canbo01"),
                "Audit log should contain ACCOUNT_PROFILE_UPDATED with exact actor, target, and username"
        );
        assertFalse(logs.contains("b@example.com"), "Logs must not contain email");
        assertFalse(logs.contains("0987654321"), "Logs must not contain phone");
    }

    @Test
    void updateProfileNormalizesBlankEmailAndPhoneToNull() throws Exception {
        UserAccount staff = testUsers.create("canbo_blank", Role.STAFF, AccountStatus.ACTIVE, false);
        staff.setEmail("old@example.com");
        staff.setPhone("0912345678");
        staff = userAccountRepository.save(staff);

        String body = objectMapper.writeValueAsString(Map.of(
                "fullName", "Cán Bộ Mới",
                "email", "",
                "phone", "   "
        ));

        mockMvc.perform(put("/api/admin/users/{id}", staff.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Cán Bộ Mới"))
                .andExpect(jsonPath("$.email", nullValue()))
                .andExpect(jsonPath("$.phone", nullValue()));

        UserAccount reloaded = userAccountRepository.findById(staff.getId()).orElseThrow();
        assertNull(reloaded.getEmail());
        assertNull(reloaded.getPhone());
    }

    @Test
    void updateProfileKeepsOwnEmail() throws Exception {
        UserAccount staff = testUsers.create("canbo02", Role.STAFF, AccountStatus.ACTIVE, false);
        staff.setEmail("own@example.com");
        staff = userAccountRepository.save(staff);

        String body = objectMapper.writeValueAsString(Map.of(
                "fullName", "Updated Name",
                "email", "OWN@EXAMPLE.COM",
                "phone", "0912345678"
        ));

        mockMvc.perform(put("/api/admin/users/{id}", staff.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Updated Name"))
                .andExpect(jsonPath("$.email").value("own@example.com"))
                .andExpect(jsonPath("$.phone").value("0912345678"));
    }

    @Test
    void updateProfileRejectsEmailOfAnotherAccount() throws Exception {
        UserAccount owner = testUsers.create("owner01", Role.ACCOUNTANT, AccountStatus.ACTIVE, false);
        owner.setEmail("taken@example.com");
        userAccountRepository.save(owner);

        UserAccount target = testUsers.create("target01", Role.STAFF, AccountStatus.ACTIVE, false);
        target.setFullName("Original Name");
        target.setEmail("original@example.com");
        target.setPhone("0900000001");
        target = userAccountRepository.save(target);

        String body = objectMapper.writeValueAsString(Map.of(
                "fullName", "Should Not Persist",
                "email", "TAKEN@EXAMPLE.COM",
                "phone", "0999999999"
        ));

        mockMvc.perform(put("/api/admin/users/{id}", target.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"))
                .andExpect(jsonPath("$.message").value("Email đã được dùng cho tài khoản khác"))
                .andExpect(jsonPath("$.status").doesNotExist());

        UserAccount reloaded = userAccountRepository.findById(target.getId()).orElseThrow();
        assertEquals("Original Name", reloaded.getFullName());
        assertEquals("original@example.com", reloaded.getEmail());
        assertEquals("0900000001", reloaded.getPhone());
    }

    @Test
    void updateProfileUnknownId() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "fullName", "Nobody",
                "email", "nobody@example.com",
                "phone", "0912345678"
        ));

        mockMvc.perform(put("/api/admin/users/{id}", 999999L)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Không tìm thấy tài khoản"))
                .andExpect(jsonPath("$.status").doesNotExist());
    }

    @Test
    void nonAdminCannotUpdateProfile() throws Exception {
        UserAccount staff = testUsers.create("canbo03", Role.STAFF, AccountStatus.ACTIVE, false);
        String body = objectMapper.writeValueAsString(Map.of(
                "fullName", "Blocked Edit",
                "email", "blocked@example.com",
                "phone", "0912345678"
        ));

        mockMvc.perform(put("/api/admin/users/{id}", admin.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + testUsers.tokenFor(staff))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void changeRoleUpdatesAccount(CapturedOutput output) throws Exception {
        UserAccount staff = testUsers.create("canbo01", Role.STAFF, AccountStatus.ACTIVE, false);

        mockMvc.perform(put("/api/admin/users/{id}/role", staff.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("role", "ACCOUNTANT"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(staff.getId()))
                .andExpect(jsonPath("$.username").value("canbo01"))
                .andExpect(jsonPath("$.role").value("ACCOUNTANT"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(content().string(not(containsString("passwordHash"))));

        UserAccount reloaded = userAccountRepository.findById(staff.getId()).orElseThrow();
        assertEquals(Role.ACCOUNTANT, reloaded.getRole());

        String logs = output.getAll();
        assertTrue(
                logs.contains("ACCOUNT_ROLE_CHANGED actorId=" + admin.getId()
                        + " targetId=" + staff.getId()
                        + " targetUsername=canbo01 from=STAFF to=ACCOUNTANT"),
                "Audit log should contain ACCOUNT_ROLE_CHANGED with exact fields"
        );
    }

    @Test
    void demotedAdminLosesAccessImmediately() throws Exception {
        UserAccount admin2 = testUsers.create("admin2", Role.ADMIN, AccountStatus.ACTIVE, false);
        String admin2Token = testUsers.tokenFor(admin2);

        mockMvc.perform(get("/api/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin2Token))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/admin/users/{id}/role", admin2.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("role", "STAFF"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("STAFF"));

        mockMvc.perform(get("/api/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin2Token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void lockedAccountTokenRejected(CapturedOutput output) throws Exception {
        UserAccount accountant = testUsers.create("ketoan01", Role.ACCOUNTANT, AccountStatus.ACTIVE, false);
        String accountantToken = testUsers.tokenFor(accountant);

        mockMvc.perform(put("/api/admin/users/{id}/status", accountant.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "LOCKED"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("LOCKED"));

        mockMvc.perform(get("/api/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("ACCOUNT_LOCKED"));

        mockMvc.perform(put("/api/admin/users/{id}/status", accountant.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "ACTIVE"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        mockMvc.perform(get("/api/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("ketoan01"));

        String logs = output.getAll();
        assertTrue(
                logs.contains("ACCOUNT_STATUS_CHANGED actorId=" + admin.getId()
                        + " targetId=" + accountant.getId()
                        + " targetUsername=ketoan01 from=ACTIVE to=LOCKED"),
                "Audit log should contain ACCOUNT_STATUS_CHANGED for locking"
        );
        assertTrue(
                logs.contains("ACCOUNT_STATUS_CHANGED actorId=" + admin.getId()
                        + " targetId=" + accountant.getId()
                        + " targetUsername=ketoan01 from=LOCKED to=ACTIVE"),
                "Audit log should contain ACCOUNT_STATUS_CHANGED for unlocking"
        );
    }

    @Test
    void adminCannotLockOrDemoteSelf() throws Exception {
        testUsers.create("admin2", Role.ADMIN, AccountStatus.ACTIVE, false);

        mockMvc.perform(put("/api/admin/users/{id}/status", admin.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "LOCKED"))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("SELF_MODIFICATION_NOT_ALLOWED"))
                .andExpect(jsonPath("$.message")
                        .value("Không thể tự khóa, tự đổi quyền hoặc tự đặt lại mật khẩu của chính mình"))
                .andExpect(jsonPath("$.status").doesNotExist());

        mockMvc.perform(put("/api/admin/users/{id}/role", admin.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("role", "STAFF"))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("SELF_MODIFICATION_NOT_ALLOWED"))
                .andExpect(jsonPath("$.message")
                        .value("Không thể tự khóa, tự đổi quyền hoặc tự đặt lại mật khẩu của chính mình"))
                .andExpect(jsonPath("$.status").doesNotExist());

        UserAccount reloaded = userAccountRepository.findById(admin.getId()).orElseThrow();
        assertEquals(Role.ADMIN, reloaded.getRole());
        assertEquals(AccountStatus.ACTIVE, reloaded.getStatus());
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void sameValueIsNoOp(CapturedOutput output) throws Exception {
        mockMvc.perform(put("/api/admin/users/{id}/role", admin.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("role", "ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ADMIN"));

        mockMvc.perform(put("/api/admin/users/{id}/status", admin.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "ACTIVE"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        String logs = output.getAll();
        assertFalse(logs.contains("ACCOUNT_ROLE_CHANGED"), "No-op role change should not log");
        assertFalse(logs.contains("ACCOUNT_STATUS_CHANGED"), "No-op status change should not log");
    }

    @Test
    void changeRoleValidates() throws Exception {
        UserAccount staff = testUsers.create("canbo04", Role.STAFF, AccountStatus.ACTIVE, false);

        mockMvc.perform(put("/api/admin/users/{id}/role", staff.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"SUPERUSER\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        mockMvc.perform(put("/api/admin/users/{id}/role", staff.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors", hasSize(1)))
                .andExpect(jsonPath("$.errors[0].field").value("role"))
                .andExpect(jsonPath("$.errors[0].message").value("Vui lòng chọn vai trò"));
    }

    @Test
    void changeStatusValidates() throws Exception {
        UserAccount staff = testUsers.create("canbo05", Role.STAFF, AccountStatus.ACTIVE, false);

        mockMvc.perform(put("/api/admin/users/{id}/status", staff.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"DELETED\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        mockMvc.perform(put("/api/admin/users/{id}/status", staff.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors", hasSize(1)))
                .andExpect(jsonPath("$.errors[0].field").value("status"))
                .andExpect(jsonPath("$.errors[0].message").value("Vui lòng chọn trạng thái"));
    }

    @Test
    void changeRoleAndStatusUnknownIdReturn404() throws Exception {
        mockMvc.perform(put("/api/admin/users/{id}/role", 999999L)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("role", "STAFF"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Không tìm thấy tài khoản"));

        mockMvc.perform(put("/api/admin/users/{id}/status", 999999L)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "LOCKED"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Không tìm thấy tài khoản"));
    }

    @Test
    void nonAdminCannotChangeRoleOrStatus() throws Exception {
        UserAccount staff = testUsers.create("canbo06", Role.STAFF, AccountStatus.ACTIVE, false);
        String staffToken = testUsers.tokenFor(staff);

        mockMvc.perform(put("/api/admin/users/{id}/role", admin.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("role", "STAFF"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mockMvc.perform(put("/api/admin/users/{id}/status", admin.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "LOCKED"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void resetPasswordRevokesOldTokensAndForcesChange() throws Exception {
        UserAccount accountant = testUsers.create("ketoan_reset", Role.ACCOUNTANT, AccountStatus.ACTIVE, false);
        String oldToken = testUsers.tokenIssuedInPast(accountant, Duration.ofMinutes(1));

        mockMvc.perform(get("/api/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + oldToken))
                .andExpect(status().isOk());

        MvcResult result = mockMvc.perform(post("/api/admin/users/{id}/reset-password", accountant.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.temporaryPassword", matchesPattern(TEMP_PASSWORD_PATTERN)))
                .andExpect(content().string(not(containsString("passwordHash"))))
                .andReturn();

        String generatedPassword = objectMapper.readTree(result.getResponse().getContentAsString())
                .get("temporaryPassword")
                .asText();

        mockMvc.perform(get("/api/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + oldToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("Phiên đăng nhập không hợp lệ hoặc đã hết hạn"))
                .andExpect(jsonPath("$.status").doesNotExist());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "ketoan_reset",
                                "password", generatedPassword
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.mustChangePassword").value(true));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "ketoan_reset",
                                "password", TestUsers.DEFAULT_PASSWORD
                        ))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("BAD_CREDENTIALS"));

        UserAccount reloaded = userAccountRepository.findById(accountant.getId()).orElseThrow();
        assertTrue(reloaded.isMustChangePassword());
        assertNotNull(reloaded.getPasswordChangedAt());
        assertTrue(passwordEncoder.matches(generatedPassword, reloaded.getPasswordHash()));
    }

    @Test
    void resetPasswordWorksOnLockedAccount() throws Exception {
        UserAccount locked = testUsers.create("locked_reset", Role.STAFF, AccountStatus.LOCKED, false);

        MvcResult result = mockMvc.perform(post("/api/admin/users/{id}/reset-password", locked.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.temporaryPassword", matchesPattern(TEMP_PASSWORD_PATTERN)))
                .andReturn();

        String generatedPassword = objectMapper.readTree(result.getResponse().getContentAsString())
                .get("temporaryPassword")
                .asText();

        UserAccount reloaded = userAccountRepository.findById(locked.getId()).orElseThrow();
        assertEquals(AccountStatus.LOCKED, reloaded.getStatus());
        assertTrue(reloaded.isMustChangePassword());
        assertNotNull(reloaded.getPasswordChangedAt());
        assertTrue(passwordEncoder.matches(generatedPassword, reloaded.getPasswordHash()));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "locked_reset",
                                "password", generatedPassword
                        ))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("ACCOUNT_LOCKED"));
    }

    @Test
    void resetWithEmptyObjectGenerates() throws Exception {
        UserAccount staff = testUsers.create("empty_reset", Role.STAFF, AccountStatus.ACTIVE, false);

        mockMvc.perform(post("/api/admin/users/{id}/reset-password", staff.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.temporaryPassword", matchesPattern(TEMP_PASSWORD_PATTERN)));

        Map<String, Object> nullPasswordMap = new LinkedHashMap<>();
        nullPasswordMap.put("temporaryPassword", null);
        mockMvc.perform(post("/api/admin/users/{id}/reset-password", staff.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(nullPasswordMap)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.temporaryPassword", matchesPattern(TEMP_PASSWORD_PATTERN)));

        mockMvc.perform(post("/api/admin/users/{id}/reset-password", staff.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("temporaryPassword", "   "))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.temporaryPassword", matchesPattern(TEMP_PASSWORD_PATTERN)));

        mockMvc.perform(post("/api/admin/users/{id}/reset-password", staff.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.temporaryPassword", matchesPattern(TEMP_PASSWORD_PATTERN)));
    }

    @Test
    void resetWithTypedPasswordReturnsNull() throws Exception {
        UserAccount accountant = testUsers.create("typed_reset", Role.ACCOUNTANT, AccountStatus.ACTIVE, false);
        String oldToken = testUsers.tokenIssuedInPast(accountant, Duration.ofMinutes(1));

        mockMvc.perform(post("/api/admin/users/{id}/reset-password", accountant.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("temporaryPassword", "Chosen123"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasKey("temporaryPassword")))
                .andExpect(jsonPath("$.temporaryPassword", nullValue()));

        mockMvc.perform(get("/api/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + oldToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"typed_reset\",\"password\":\"Chosen123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.mustChangePassword").value(true));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"typed_reset\",\"password\":\"" + TestUsers.DEFAULT_PASSWORD + "\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("BAD_CREDENTIALS"));
    }

    @Test
    void resetPreservesSurroundingSpacesInTypedPassword() throws Exception {
        UserAccount staff = testUsers.create("spaced_reset", Role.STAFF, AccountStatus.ACTIVE, false);

        mockMvc.perform(post("/api/admin/users/{id}/reset-password", staff.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("temporaryPassword", " Chosen123 "))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasKey("temporaryPassword")))
                .andExpect(jsonPath("$.temporaryPassword", nullValue()));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"spaced_reset\",\"password\":\" Chosen123 \"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.mustChangePassword").value(true));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"spaced_reset\",\"password\":\"Chosen123\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("BAD_CREDENTIALS"));
    }

    @Test
    void resetRejectsWeakTypedPassword() throws Exception {
        UserAccount staff = testUsers.create("weak_reset", Role.STAFF, AccountStatus.ACTIVE, false);
        String oldToken = testUsers.tokenIssuedInPast(staff, Duration.ofMinutes(1));

        mockMvc.perform(post("/api/admin/users/{id}/reset-password", staff.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("temporaryPassword", "abcdefgh"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[?(@.field == 'temporaryPassword')].message",
                        hasItem("Mật khẩu tối thiểu 8 ký tự (tối đa 72 byte), gồm cả chữ và số")));

        mockMvc.perform(get("/api/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + oldToken))
                .andExpect(status().isOk());

        UserAccount reloaded = userAccountRepository.findById(staff.getId()).orElseThrow();
        assertFalse(reloaded.isMustChangePassword());
        assertNull(reloaded.getPasswordChangedAt());
    }

    @Test
    void resetTwiceGivesDifferentPasswords() throws Exception {
        UserAccount staff = testUsers.create("twice_reset", Role.STAFF, AccountStatus.ACTIVE, false);

        MvcResult first = mockMvc.perform(post("/api/admin/users/{id}/reset-password", staff.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();
        MvcResult second = mockMvc.perform(post("/api/admin/users/{id}/reset-password", staff.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();

        String pw1 = objectMapper.readTree(first.getResponse().getContentAsString()).get("temporaryPassword").asText();
        String pw2 = objectMapper.readTree(second.getResponse().getContentAsString()).get("temporaryPassword").asText();
        assertNotEquals(pw1, pw2);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("username", "twice_reset", "password", pw1))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("BAD_CREDENTIALS"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("username", "twice_reset", "password", pw2))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.mustChangePassword").value(true));
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void resetPasswordIsAuditedWithoutPassword(CapturedOutput output) throws Exception {
        UserAccount target = testUsers.create("audit_reset", Role.ACCOUNTANT, AccountStatus.ACTIVE, false);

        MvcResult genResult = mockMvc.perform(post("/api/admin/users/{id}/reset-password", target.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();
        String generatedPassword = objectMapper.readTree(genResult.getResponse().getContentAsString())
                .get("temporaryPassword")
                .asText();

        String typedPassword = "Chosen123";
        mockMvc.perform(post("/api/admin/users/{id}/reset-password", target.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("temporaryPassword", typedPassword))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasKey("temporaryPassword")))
                .andExpect(jsonPath("$.temporaryPassword", nullValue()));

        mockMvc.perform(get("/api/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("temporaryPassword"))))
                .andExpect(content().string(not(containsString(generatedPassword))))
                .andExpect(content().string(not(containsString(typedPassword))));

        mockMvc.perform(get("/api/admin/users/{id}", target.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("temporaryPassword"))))
                .andExpect(content().string(not(containsString(generatedPassword))))
                .andExpect(content().string(not(containsString(typedPassword))));

        String logs = output.getAll();
        assertTrue(
                logs.contains("ACCOUNT_PASSWORD_RESET actorId=" + admin.getId()
                        + " targetId=" + target.getId()
                        + " targetUsername=audit_reset passwordSource=GENERATED"),
                "Audit log should contain ACCOUNT_PASSWORD_RESET with exact fields for generated password"
        );
        assertTrue(
                logs.contains("ACCOUNT_PASSWORD_RESET actorId=" + admin.getId()
                        + " targetId=" + target.getId()
                        + " targetUsername=audit_reset passwordSource=ENTERED"),
                "Audit log should contain ACCOUNT_PASSWORD_RESET with exact fields for entered password"
        );
        assertFalse(logs.contains(generatedPassword), "Logs must not contain generated temporary password");
        assertFalse(logs.contains(typedPassword), "Logs must not contain typed temporary password");
    }

    @Test
    void adminCannotResetOwnPassword() throws Exception {
        mockMvc.perform(post("/api/admin/users/{id}/reset-password", admin.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("SELF_MODIFICATION_NOT_ALLOWED"))
                .andExpect(jsonPath("$.message")
                        .value("Không thể tự khóa, tự đổi quyền hoặc tự đặt lại mật khẩu của chính mình"))
                .andExpect(jsonPath("$.status").doesNotExist());

        mockMvc.perform(post("/api/admin/users/{id}/reset-password", admin.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("temporaryPassword", "Chosen123"))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("SELF_MODIFICATION_NOT_ALLOWED"))
                .andExpect(jsonPath("$.message")
                        .value("Không thể tự khóa, tự đổi quyền hoặc tự đặt lại mật khẩu của chính mình"))
                .andExpect(jsonPath("$.status").doesNotExist());

        UserAccount reloaded = userAccountRepository.findById(admin.getId()).orElseThrow();
        assertFalse(reloaded.isMustChangePassword());
        assertNull(reloaded.getPasswordChangedAt());
        assertTrue(passwordEncoder.matches(TestUsers.DEFAULT_PASSWORD, reloaded.getPasswordHash()));
    }

    @Test
    void resetPasswordUnknownIdAndAuthorization() throws Exception {
        UserAccount staff = testUsers.create("staff_reset", Role.STAFF, AccountStatus.ACTIVE, false);
        UserAccount accountant = testUsers.create("acct_reset", Role.ACCOUNTANT, AccountStatus.ACTIVE, false);
        UserAccount pendingAdmin = testUsers.create("pending_reset_admin", Role.ADMIN, AccountStatus.ACTIVE, true);

        mockMvc.perform(post("/api/admin/users/{id}/reset-password", 999999L)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Không tìm thấy tài khoản"))
                .andExpect(jsonPath("$.status").doesNotExist());

        mockMvc.perform(post("/api/admin/users/{id}/reset-password", admin.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + testUsers.tokenFor(staff)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mockMvc.perform(post("/api/admin/users/{id}/reset-password", admin.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + testUsers.tokenFor(accountant)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mockMvc.perform(post("/api/admin/users/{id}/reset-password", staff.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + testUsers.tokenFor(pendingAdmin)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PASSWORD_CHANGE_REQUIRED"));
    }
}
