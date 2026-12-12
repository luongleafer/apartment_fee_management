package com.bluemoon.identity;

import com.bluemoon.common.exception.ApiErrorWriter;
import com.bluemoon.identity.entity.AccountStatus;
import com.bluemoon.identity.entity.Role;
import com.bluemoon.identity.entity.UserAccount;
import com.bluemoon.identity.repository.UserAccountRepository;
import com.bluemoon.identity.security.JwtAuthenticationFilter;
import com.bluemoon.identity.security.JwtProperties;
import com.bluemoon.identity.security.JwtService;
import com.bluemoon.support.TestUsers;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Date;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityPipelineTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TestUsers testUsers;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private JwtProperties jwtProperties;

    @Autowired
    private Clock clock;

    @Autowired
    private ApiErrorWriter apiErrorWriter;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        userAccountRepository.deleteAll();
    }

    @Test
    void noTokenReturns401() throws Exception {
        mockMvc.perform(get("/api/test/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.status").doesNotExist());
    }

    @Test
    void garbageTokenReturns401() throws Exception {
        mockMvc.perform(get("/api/test/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer abc"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.status").doesNotExist());
    }

    @Test
    void expiredTokenReturns401() throws Exception {
        UserAccount staff = testUsers.create("expired_staff", Role.STAFF, AccountStatus.ACTIVE, false);
        Clock pastClock = Clock.offset(clock, Duration.ofHours(-9));
        JwtService pastJwtService = new JwtService(jwtProperties, pastClock);
        String expiredToken = pastJwtService.issue(staff).token();

        mockMvc.perform(get("/api/test/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + expiredToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void validTokenExposesCurrentUser() throws Exception {
        UserAccount staff = testUsers.create("staff01", Role.STAFF, AccountStatus.ACTIVE, false);
        String token = testUsers.tokenFor(staff);

        mockMvc.perform(get("/api/test/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(staff.getId()))
                .andExpect(jsonPath("$.username").value("staff01"))
                .andExpect(jsonPath("$.role").value("STAFF"))
                .andExpect(jsonPath("$.mustChangePassword").value(false));
    }

    @Test
    void tokenClaimsMatchContract() {
        UserAccount staff = testUsers.create("claims_staff", Role.STAFF, AccountStatus.ACTIVE, false);
        String token = testUsers.tokenFor(staff);

        Claims claims = Jwts.parser()
                .verifyWith(Keys.hmacShaKeyFor(Decoders.BASE64.decode(jwtProperties.secret())))
                .build()
                .parseSignedClaims(token)
                .getPayload();

        assertEquals("claims_staff", claims.getSubject());
        assertEquals(staff.getId(), claims.get("uid", Number.class).longValue());
        assertEquals("STAFF", claims.get("role", String.class));
        assertNotNull(claims.getIssuedAt());
        assertNotNull(claims.getExpiration());
        long diffSeconds = (claims.getExpiration().getTime() - claims.getIssuedAt().getTime()) / 1000L;
        assertEquals(Duration.ofHours(8).toSeconds(), diffSeconds);
    }

    @Test
    void lockedAfterIssueReturns401AccountLocked() throws Exception {
        UserAccount staff = testUsers.create("to_lock", Role.STAFF, AccountStatus.ACTIVE, false);
        String token = testUsers.tokenFor(staff);

        staff.setStatus(AccountStatus.LOCKED);
        userAccountRepository.save(staff);

        mockMvc.perform(get("/api/test/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("ACCOUNT_LOCKED"));
    }

    @Test
    void roleFromDatabaseNotFromToken() throws Exception {
        UserAccount user = testUsers.create("demoted_admin", Role.ADMIN, AccountStatus.ACTIVE, false);
        String token = testUsers.tokenFor(user);

        user.setRole(Role.STAFF);
        userAccountRepository.save(user);

        mockMvc.perform(get("/api/test/admin-only")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void wrongRoleReturns403Json() throws Exception {
        UserAccount staff = testUsers.create("staff_no_admin", Role.STAFF, AccountStatus.ACTIVE, false);
        String token = testUsers.tokenFor(staff);

        mockMvc.perform(get("/api/test/admin-only")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"))
                .andExpect(jsonPath("$.status").doesNotExist());
    }

    @Test
    void mustChangePasswordBlocksOtherEndpoints() throws Exception {
        UserAccount staff = testUsers.create("first_login_user", Role.STAFF, AccountStatus.ACTIVE, true);
        String token = testUsers.tokenFor(staff);

        mockMvc.perform(get("/api/test/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PASSWORD_CHANGE_REQUIRED"));
    }

    @Test
    void corsPreflightFromFrontendAllowed() throws Exception {
        mockMvc.perform(options("/api/test/me")
                        .header(HttpHeaders.ORIGIN, "http://localhost:3000")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:3000"));

        mockMvc.perform(options("/api/test/me")
                        .header(HttpHeaders.ORIGIN, "http://evil.example")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"))
                .andExpect(status().isForbidden());
    }

    @Test
    void corsHeadersPresentOn401FromJwtFilter() throws Exception {
        mockMvc.perform(get("/api/test/me")
                        .header(HttpHeaders.ORIGIN, "http://localhost:3000")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer garbage"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:3000"));
    }

    @Test
    void exportFilenameHeaderExposed() throws Exception {
        UserAccount staff = testUsers.create("cors_staff", Role.STAFF, AccountStatus.ACTIVE, false);
        String token = testUsers.tokenFor(staff);

        mockMvc.perform(get("/api/test/me")
                        .header(HttpHeaders.ORIGIN, "http://localhost:3000")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS, containsString("Content-Disposition")));
    }

    @Test
    void weakJwtSecretFailsAtStartup() {
        String shortSecret = Base64.getEncoder().encodeToString("too-short-key".getBytes());
        JwtProperties weakProps = new JwtProperties(shortSecret, Duration.ofHours(8));
        assertThrows(RuntimeException.class, () -> new JwtService(weakProps, clock));
    }

    @Test
    void swaggerIsPublic() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("BlueMoon API"))
                .andExpect(jsonPath("$.security[0].bearerAuth").exists())
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.type").value("http"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.bearerFormat").value("JWT"));
    }

    @Test
    void notAcceptableOnGetMeReturns406Json() throws Exception {
        UserAccount staff = testUsers.create("accept_me", Role.STAFF, AccountStatus.ACTIVE, false);
        String token = testUsers.tokenFor(staff);

        mockMvc.perform(get("/api/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .accept(MediaType.TEXT_PLAIN))
                .andExpect(status().isNotAcceptable())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value("Dữ liệu không hợp lệ"))
                .andExpect(jsonPath("$.status").doesNotExist());
    }

    @Test
    void notAcceptableOnLoginReturns406Json() throws Exception {
        testUsers.create("accept_login", Role.STAFF, AccountStatus.ACTIVE, false);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.TEXT_PLAIN)
                        .content("{\"username\":\"accept_login\",\"password\":\"" + TestUsers.DEFAULT_PASSWORD + "\"}"))
                .andExpect(status().isNotAcceptable())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value("Dữ liệu không hợp lệ"))
                .andExpect(jsonPath("$.status").doesNotExist());
    }

    @Test
    void tokenSignedWithDifferentKeyReturns401() throws Exception {
        UserAccount user = testUsers.create("staff1", Role.STAFF, AccountStatus.ACTIVE, false);
        SecretKey otherKey = Jwts.SIG.HS256.key().build();
        String token = Jwts.builder()
                .subject("staff1")
                .claim("uid", user.getId())
                .issuedAt(Date.from(clock.instant()))
                .expiration(Date.from(clock.instant().plus(Duration.ofHours(1))))
                .signWith(otherKey)
                .compact();

        expectInvalidSession(token);
    }

    @Test
    void tokenWithTamperedPayloadReturns401() throws Exception {
        UserAccount user = testUsers.create("staff1", Role.STAFF, AccountStatus.ACTIVE, false);
        UserAccount other = testUsers.create("staff2", Role.ADMIN, AccountStatus.ACTIVE, false);
        String[] parts = testUsers.tokenFor(user).split("\\.");
        String payload = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
        String forged = payload.replace("\"uid\":" + user.getId(), "\"uid\":" + other.getId());
        assertNotEquals(payload, forged);
        String forgedPayload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(forged.getBytes(StandardCharsets.UTF_8));

        expectInvalidSession(parts[0] + "." + forgedPayload + "." + parts[2]);
    }

    @Test
    void unsignedTokenReturns401() throws Exception {
        UserAccount user = testUsers.create("staff1", Role.STAFF, AccountStatus.ACTIVE, false);
        String token = Jwts.builder()
                .subject("staff1")
                .claim("uid", user.getId())
                .issuedAt(Date.from(clock.instant()))
                .expiration(Date.from(clock.instant().plus(Duration.ofHours(1))))
                .compact();

        expectInvalidSession(token);
    }

    @Test
    void deletedUserReturns401() throws Exception {
        UserAccount user = testUsers.create("staff1", Role.STAFF, AccountStatus.ACTIVE, false);
        String token = testUsers.tokenFor(user);
        userAccountRepository.deleteAll();

        expectInvalidSession(token);
    }

    @Test
    void tokenWorksWhenPasswordChangedAtIsNull() throws Exception {
        UserAccount user = testUsers.create("pw_null", Role.STAFF, AccountStatus.ACTIVE, false);
        String token = testUsers.tokenFor(user);

        mockMvc.perform(get("/api/test/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("pw_null"));
    }

    @Test
    void tokenIssuedBeforePasswordChangedAtReturns401() throws Exception {
        UserAccount user = testUsers.create("pw_revoked", Role.STAFF, AccountStatus.ACTIVE, false);
        Instant changeInstant = clock.instant().truncatedTo(ChronoUnit.SECONDS).minusSeconds(60);
        user.setPasswordChangedAt(LocalDateTime.ofInstant(changeInstant, clock.getZone()));
        userAccountRepository.save(user);

        JwtService beforeChangeJwt = new JwtService(
                jwtProperties,
                Clock.fixed(changeInstant.minusSeconds(1), clock.getZone())
        );
        String staleToken = beforeChangeJwt.issue(user).token();

        expectInvalidSession(staleToken);
    }

    @Test
    void tokenIssuedAtExactPasswordChangedAtIsAccepted() throws Exception {
        UserAccount user = testUsers.create("pw_same_sec", Role.STAFF, AccountStatus.ACTIVE, false);
        Instant changeInstant = clock.instant().truncatedTo(ChronoUnit.SECONDS).minusSeconds(60);
        user.setPasswordChangedAt(LocalDateTime.ofInstant(changeInstant, clock.getZone()));
        userAccountRepository.save(user);

        JwtService atChangeJwt = new JwtService(
                jwtProperties,
                Clock.fixed(changeInstant, clock.getZone())
        );
        String tokenAtChange = atChangeJwt.issue(user).token();

        mockMvc.perform(get("/api/test/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenAtChange))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("pw_same_sec"));
    }

    @Test
    void tokenIssuedAfterPasswordChangedAtIsAccepted() throws Exception {
        UserAccount user = testUsers.create("pw_after", Role.STAFF, AccountStatus.ACTIVE, false);
        Instant changeInstant = clock.instant().truncatedTo(ChronoUnit.SECONDS).minusSeconds(60);
        user.setPasswordChangedAt(LocalDateTime.ofInstant(changeInstant, clock.getZone()));
        userAccountRepository.save(user);

        JwtService afterChangeJwt = new JwtService(
                jwtProperties,
                Clock.fixed(changeInstant.plusSeconds(1), clock.getZone())
        );
        String freshToken = afterChangeJwt.issue(user).token();

        mockMvc.perform(get("/api/test/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + freshToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("pw_after"));
    }

    @Test
    void revokedTokenOnLockedAccountReturns401() throws Exception {
        UserAccount user = testUsers.create("pw_locked", Role.STAFF, AccountStatus.LOCKED, false);
        Instant changeInstant = clock.instant().truncatedTo(ChronoUnit.SECONDS).minusSeconds(60);
        user.setPasswordChangedAt(LocalDateTime.ofInstant(changeInstant, clock.getZone()));
        userAccountRepository.save(user);

        JwtService beforeChangeJwt = new JwtService(
                jwtProperties,
                Clock.fixed(changeInstant.minusSeconds(1), clock.getZone())
        );
        String staleToken = beforeChangeJwt.issue(user).token();

        expectInvalidSession(staleToken);
    }

    @Test
    void revocationCheckUsesClockZoneNotDefaultOrVietnamZone() throws Exception {
        ZoneId kiritimatiZone = ZoneId.of("Pacific/Kiritimati");
        Instant changeInstant = Instant.parse("2026-12-12T08:00:00Z");
        Clock kiritimatiClock = Clock.fixed(changeInstant, kiritimatiZone);

        UserAccount user = testUsers.create("pw_zone", Role.STAFF, AccountStatus.ACTIVE, false);
        user.setPasswordChangedAt(LocalDateTime.ofInstant(changeInstant, kiritimatiZone));
        userAccountRepository.save(user);

        JwtService kiritimatiJwt = new JwtService(jwtProperties, kiritimatiClock);
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(
                kiritimatiJwt,
                userAccountRepository,
                apiErrorWriter,
                kiritimatiClock
        );

        String tokenAtChange = kiritimatiJwt.issue(user, changeInstant).token();
        String tokenBeforeChange = kiritimatiJwt.issue(user, changeInstant.minusSeconds(1)).token();

        try {
            SecurityContextHolder.clearContext();
            MockHttpServletRequest acceptedReq = new MockHttpServletRequest("GET", "/api/test/me");
            acceptedReq.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + tokenAtChange);
            MockHttpServletResponse acceptedRes = new MockHttpServletResponse();
            MockFilterChain acceptedChain = new MockFilterChain();

            filter.doFilter(acceptedReq, acceptedRes, acceptedChain);

            assertNotNull(acceptedChain.getRequest());
            assertNotNull(SecurityContextHolder.getContext().getAuthentication());

            SecurityContextHolder.clearContext();
            MockHttpServletRequest revokedReq = new MockHttpServletRequest("GET", "/api/test/me");
            revokedReq.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + tokenBeforeChange);
            MockHttpServletResponse revokedRes = new MockHttpServletResponse();
            MockFilterChain revokedChain = new MockFilterChain();

            filter.doFilter(revokedReq, revokedRes, revokedChain);

            assertNull(revokedChain.getRequest());
            assertEquals(401, revokedRes.getStatus());
            JsonNode body = objectMapper.readTree(revokedRes.getContentAsString(StandardCharsets.UTF_8));
            assertEquals("UNAUTHORIZED", body.get("code").asText());
            assertEquals("Phiên đăng nhập không hợp lệ hoặc đã hết hạn", body.get("message").asText());
            assertFalse(body.has("status"));
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void mustChangePasswordAllowlistIsExactPathAndMethod() throws Exception {
        UserAccount user = testUsers.create("fresh", Role.STAFF, AccountStatus.ACTIVE, true);
        String token = "Bearer " + testUsers.tokenFor(user);

        // Allowlisted requests pass the filter: the controller answers (200, and 400 for the missing body)
        // instead of 403 PASSWORD_CHANGE_REQUIRED from the filter.
        mockMvc.perform(get("/api/me").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("fresh"));
        mockMvc.perform(put("/api/me/password").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        mockMvc.perform(get("/api/auth/anything").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));

        // Same paths with another method, and look-alike paths, stay blocked.
        mockMvc.perform(put("/api/me").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PASSWORD_CHANGE_REQUIRED"));
        mockMvc.perform(get("/api/me/password").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PASSWORD_CHANGE_REQUIRED"));
        mockMvc.perform(get("/api/me/other").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PASSWORD_CHANGE_REQUIRED"));
        mockMvc.perform(get("/api/authx/login").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PASSWORD_CHANGE_REQUIRED"));
    }

    private void expectInvalidSession(String token) throws Exception {
        mockMvc.perform(get("/api/test/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("Phiên đăng nhập không hợp lệ hoặc đã hết hạn"))
                .andExpect(jsonPath("$.status").doesNotExist());
    }
}
