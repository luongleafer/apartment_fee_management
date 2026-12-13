package com.bluemoon.identity;

import com.bluemoon.identity.dto.CreateUserRequest;
import com.bluemoon.identity.dto.CreatedUserResponse;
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

        assertTrue(request.toString().contains("temporaryPassword=[REDACTED]"));
        assertFalse(request.toString().contains(secret));
        assertTrue(created.toString().contains("temporaryPassword=[REDACTED]"));
        assertFalse(created.toString().contains(secret));
        assertTrue(reset.toString().contains("temporaryPassword=[REDACTED]"));
        assertFalse(reset.toString().contains(secret));
    }
}
