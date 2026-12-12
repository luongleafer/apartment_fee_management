package com.bluemoon.identity;

import com.bluemoon.identity.entity.AccountStatus;
import com.bluemoon.identity.entity.Role;
import com.bluemoon.identity.entity.UserAccount;
import com.bluemoon.identity.repository.UserAccountRepository;
import com.bluemoon.identity.security.JwtProperties;
import com.bluemoon.identity.security.JwtService;
import com.bluemoon.support.TestUsers;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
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
class MeControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TestUsers testUsers;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtProperties jwtProperties;

    @Autowired
    private Clock clock;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        userAccountRepository.deleteAll();
    }

    @Test
    void getMeReturnsProfile() throws Exception {
        UserAccount accountant = testUsers.create("ketoan01", Role.ACCOUNTANT, AccountStatus.ACTIVE, false);
        accountant.setFullName("Nguyễn Văn A");
        accountant.setEmail("a@example.com");
        accountant.setPhone("0912345678");
        accountant.setLastLoginAt(LocalDateTime.of(2026, 12, 8, 9, 30, 0));
        accountant = userAccountRepository.save(accountant);

        String token = testUsers.tokenFor(accountant);

        mockMvc.perform(get("/api/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(accountant.getId()))
                .andExpect(jsonPath("$.username").value("ketoan01"))
                .andExpect(jsonPath("$.fullName").value("Nguyễn Văn A"))
                .andExpect(jsonPath("$.email").value("a@example.com"))
                .andExpect(jsonPath("$.phone").value("0912345678"))
                .andExpect(jsonPath("$.role").value("ACCOUNTANT"))
                .andExpect(jsonPath("$.mustChangePassword").value(false))
                .andExpect(jsonPath("$.lastLoginAt").value("2026-12-08T09:30:00"))
                .andExpect(content().string(not(containsString("passwordHash"))));
    }

    @Test
    void changePasswordWrongCurrent() throws Exception {
        UserAccount staff = testUsers.create("pw_wrong", Role.STAFF, AccountStatus.ACTIVE, false);
        String token = testUsers.tokenFor(staff);

        mockMvc.perform(put("/api/me/password")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"Wrong123\",\"newPassword\":\"NewPass123\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("WRONG_CURRENT_PASSWORD"));
    }

    @Test
    void changePasswordOver72ByteCurrent() throws Exception {
        String exact72 = "a1" + "x".repeat(70);
        UserAccount staff = testUsers.create("pw_over72", Role.STAFF, AccountStatus.ACTIVE, false);
        staff.setPasswordHash(passwordEncoder.encode(exact72));
        userAccountRepository.save(staff);
        String token = testUsers.tokenFor(staff);

        mockMvc.perform(put("/api/me/password")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"" + exact72 + "X\",\"newPassword\":\"NewPass123\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("WRONG_CURRENT_PASSWORD"));
    }

    @Test
    void changePasswordWeakOrTooLongNew() throws Exception {
        UserAccount staff = testUsers.create("pw_weak", Role.STAFF, AccountStatus.ACTIVE, false);
        String token = testUsers.tokenFor(staff);

        mockMvc.perform(put("/api/me/password")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"" + TestUsers.DEFAULT_PASSWORD + "\",\"newPassword\":\"abcdefgh\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[0].field").value("newPassword"));

        String tooLongVietnamese = "Mậtkhẩu1".repeat(8);
        mockMvc.perform(put("/api/me/password")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"" + TestUsers.DEFAULT_PASSWORD + "\",\"newPassword\":\"" + tooLongVietnamese + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors", hasSize(1)))
                .andExpect(jsonPath("$.errors[0].field").value("newPassword"));

        mockMvc.perform(put("/api/me/password")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"" + TestUsers.DEFAULT_PASSWORD + "\",\"newPassword\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors", hasSize(1)))
                .andExpect(jsonPath("$.errors[0].field").value("newPassword"));

        mockMvc.perform(put("/api/me/password")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"\",\"newPassword\":\"ValidPass1\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors", hasSize(1)))
                .andExpect(jsonPath("$.errors[0].field").value("currentPassword"))
                .andExpect(jsonPath("$.errors[0].message").value("Không được để trống"));
    }

    @Test
    void firstLoginFlow() throws Exception {
        UserAccount staff = testUsers.create("first01", Role.STAFF, AccountStatus.ACTIVE, true);
        String oldToken = tokenIssuedInPast(staff, Duration.ofMinutes(1));

        mockMvc.perform(get("/api/test/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + oldToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PASSWORD_CHANGE_REQUIRED"));

        mockMvc.perform(get("/api/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + oldToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mustChangePassword").value(true));

        MvcResult changeResult = mockMvc.perform(put("/api/me/password")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + oldToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"" + TestUsers.DEFAULT_PASSWORD + "\",\"newPassword\":\"BrandNew1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token", notNullValue()))
                .andExpect(jsonPath("$.expiresAt", matchesPattern("^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}$")))
                .andExpect(jsonPath("$.user.id").value(staff.getId()))
                .andExpect(jsonPath("$.user.username").value("first01"))
                .andExpect(jsonPath("$.user.role").value("STAFF"))
                .andExpect(jsonPath("$.user.mustChangePassword").value(false))
                .andExpect(content().string(not(containsString("passwordHash"))))
                .andReturn();

        String newToken = objectMapper.readTree(changeResult.getResponse().getContentAsString())
                .get("token")
                .asText();

        mockMvc.perform(get("/api/test/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + newToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mustChangePassword").value(false));

        mockMvc.perform(get("/api/test/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + oldToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("Phiên đăng nhập không hợp lệ hoặc đã hết hạn"))
                .andExpect(jsonPath("$.status").doesNotExist());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"first01\",\"password\":\"BrandNew1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.mustChangePassword").value(false));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"first01\",\"password\":\"" + TestUsers.DEFAULT_PASSWORD + "\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("BAD_CREDENTIALS"));
    }

    @Test
    void changePasswordToSamePasswordIsRejected() throws Exception {
        UserAccount fresh = testUsers.create("pw_same", Role.STAFF, AccountStatus.ACTIVE, true);
        String token = testUsers.tokenFor(fresh);

        mockMvc.perform(put("/api/me/password")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"" + TestUsers.DEFAULT_PASSWORD
                                + "\",\"newPassword\":\"" + TestUsers.DEFAULT_PASSWORD + "\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("PASSWORD_UNCHANGED"));

        UserAccount reloaded = userAccountRepository.findById(fresh.getId()).orElseThrow();
        assertTrue(reloaded.isMustChangePassword());
    }

    @Test
    void changePasswordRevokesOldTokenAndReturnsWorkingNewToken() throws Exception {
        UserAccount staff = testUsers.create("pw_revoke", Role.STAFF, AccountStatus.ACTIVE, false);
        String oldToken = tokenIssuedInPast(staff, Duration.ofMinutes(1));

        MvcResult result = mockMvc.perform(put("/api/me/password")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + oldToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"" + TestUsers.DEFAULT_PASSWORD + "\",\"newPassword\":\"FreshPass1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token", notNullValue()))
                .andExpect(jsonPath("$.expiresAt", matchesPattern("^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}$")))
                .andExpect(jsonPath("$.user.username").value("pw_revoke"))
                .andExpect(jsonPath("$.user.mustChangePassword").value(false))
                .andReturn();

        String newToken = objectMapper.readTree(result.getResponse().getContentAsString())
                .get("token")
                .asText();

        mockMvc.perform(get("/api/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + oldToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("Phiên đăng nhập không hợp lệ hoặc đã hết hạn"))
                .andExpect(jsonPath("$.status").doesNotExist());

        mockMvc.perform(get("/api/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + newToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("pw_revoke"));
    }

    @Test
    void failedPasswordChangesKeepPasswordChangedAtAndOldTokenValid() throws Exception {
        UserAccount staff = testUsers.create("pw_fail_noop", Role.STAFF, AccountStatus.ACTIVE, false);
        LocalDateTime initialChangedAt = LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS).minusMinutes(5);
        staff.setPasswordChangedAt(initialChangedAt);
        staff = userAccountRepository.save(staff);

        String oldToken = tokenIssuedInPast(staff, Duration.ofMinutes(1));

        mockMvc.perform(put("/api/me/password")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + oldToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"WrongPass1\",\"newPassword\":\"ValidNew1\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("WRONG_CURRENT_PASSWORD"));
        assertEquals(initialChangedAt, userAccountRepository.findById(staff.getId()).orElseThrow().getPasswordChangedAt());
        mockMvc.perform(get("/api/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + oldToken))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/me/password")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + oldToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"" + TestUsers.DEFAULT_PASSWORD + "\",\"newPassword\":\"weak\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[0].field").value("newPassword"));
        assertEquals(initialChangedAt, userAccountRepository.findById(staff.getId()).orElseThrow().getPasswordChangedAt());
        mockMvc.perform(get("/api/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + oldToken))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/me/password")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + oldToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"" + TestUsers.DEFAULT_PASSWORD
                                + "\",\"newPassword\":\"" + TestUsers.DEFAULT_PASSWORD + "\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("PASSWORD_UNCHANGED"));
        assertEquals(initialChangedAt, userAccountRepository.findById(staff.getId()).orElseThrow().getPasswordChangedAt());
        mockMvc.perform(get("/api/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + oldToken))
                .andExpect(status().isOk());
    }

    @Test
    void changePasswordTwiceInARowWithReturnedToken() throws Exception {
        UserAccount staff = testUsers.create("pw_twice", Role.STAFF, AccountStatus.ACTIVE, false);
        String token1 = tokenIssuedInPast(staff, Duration.ofMinutes(1));

        MvcResult firstResult = mockMvc.perform(put("/api/me/password")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"" + TestUsers.DEFAULT_PASSWORD + "\",\"newPassword\":\"SecondPass1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token", notNullValue()))
                .andReturn();
        String token2 = objectMapper.readTree(firstResult.getResponse().getContentAsString())
                .get("token")
                .asText();

        mockMvc.perform(get("/api/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token1))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("Phiên đăng nhập không hợp lệ hoặc đã hết hạn"));

        MvcResult secondResult = mockMvc.perform(put("/api/me/password")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"SecondPass1\",\"newPassword\":\"ThirdPass2\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token", notNullValue()))
                .andReturn();
        String token3 = objectMapper.readTree(secondResult.getResponse().getContentAsString())
                .get("token")
                .asText();

        mockMvc.perform(get("/api/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token3))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("pw_twice"));
    }

    private String tokenIssuedInPast(UserAccount account, Duration age) {
        JwtService pastJwtService = new JwtService(jwtProperties, Clock.offset(clock, age.negated()));
        return pastJwtService.issue(account).token();
    }
}
