package com.bluemoon.common;

import com.bluemoon.identity.entity.AccountStatus;
import com.bluemoon.identity.entity.Role;
import com.bluemoon.identity.entity.UserAccount;
import com.bluemoon.identity.repository.UserAccountRepository;
import com.bluemoon.identity.security.JwtProperties;
import com.bluemoon.identity.security.JwtService;
import com.bluemoon.support.TestUsers;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Duration;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class ErrorContractTest {

    @LocalServerPort
    private int port;

    @Autowired
    private TestUsers testUsers;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtProperties jwtProperties;

    @Autowired
    private Clock clock;

    private final HttpClient httpClient = HttpClient.newHttpClient();

    @BeforeEach
    void setUp() {
        userAccountRepository.deleteAll();
    }

    @Test
    void authenticatedDirectGetErrorReturns404ApiError() throws Exception {
        UserAccount staff = testUsers.create("err_direct", Role.STAFF, AccountStatus.ACTIVE, false);
        String token = testUsers.tokenFor(staff);

        HttpResponse<String> response = sendRawGet("/error", token, "application/json");

        assertEquals(404, response.statusCode());
        JsonNode json = objectMapper.readTree(response.body());
        assertEquals("NOT_FOUND", json.get("code").asText());
        assertEquals("Không tìm thấy tài nguyên", json.get("message").asText());
        assertTrue(json.get("errors").isArray() && json.get("errors").isEmpty());
        assertFalse(json.has("status"));
    }

    @Test
    void firewallSemicolonPathReturns400ValidationError() throws Exception {
        UserAccount staff = testUsers.create("fw_semi", Role.STAFF, AccountStatus.ACTIVE, false);
        String token = testUsers.tokenFor(staff);

        HttpResponse<String> response = sendRawGet("/api/me;x=1", token, "application/json");

        assertEquals(400, response.statusCode());
        JsonNode json = objectMapper.readTree(response.body());
        assertEquals("VALIDATION_ERROR", json.get("code").asText());
        assertEquals("Dữ liệu không hợp lệ", json.get("message").asText());
        assertFalse(json.has("status"));
    }

    @Test
    void firewallDoubleSlashPathReturns400ValidationError() throws Exception {
        UserAccount staff = testUsers.create("fw_slash", Role.STAFF, AccountStatus.ACTIVE, false);
        String token = testUsers.tokenFor(staff);

        HttpResponse<String> response = sendRawGet("//api/me", token, "application/json");

        assertEquals(400, response.statusCode());
        JsonNode json = objectMapper.readTree(response.body());
        assertEquals("VALIDATION_ERROR", json.get("code").asText());
        assertEquals("Dữ liệu không hợp lệ", json.get("message").asText());
        assertFalse(json.has("status"));
    }

    @Test
    void notAcceptableOnLiveServerReturns406Json() throws Exception {
        UserAccount staff = testUsers.create("live_406", Role.STAFF, AccountStatus.ACTIVE, false);
        String token = testUsers.tokenFor(staff);

        HttpResponse<String> response = sendRawGet("/api/me", token, "text/plain");

        assertEquals(406, response.statusCode());
        assertJsonContentType(response);
        JsonNode json = objectMapper.readTree(response.body());
        assertEquals("VALIDATION_ERROR", json.get("code").asText());
        assertEquals("Dữ liệu không hợp lệ", json.get("message").asText());
        assertFalse(json.has("status"));
    }

    @Test
    void apiExceptionsUnderTextPlainAcceptReturnRealStatusAndJson() throws Exception {
        UserAccount staff = testUsers.create("b1_api_ex", Role.STAFF, AccountStatus.ACTIVE, false);
        String token = testUsers.tokenFor(staff);

        HttpResponse<String> notFound = sendRawGet("/api/test/not-found", token, "text/plain");
        assertEquals(404, notFound.statusCode());
        assertJsonContentType(notFound);
        JsonNode notFoundJson = objectMapper.readTree(notFound.body());
        assertEquals("NOT_FOUND", notFoundJson.get("code").asText());
        assertEquals("Không tìm thấy căn hộ", notFoundJson.get("message").asText());
        assertTrue(notFoundJson.get("errors").isArray() && notFoundJson.get("errors").isEmpty());
        assertFalse(notFoundJson.has("status"));

        HttpResponse<String> businessRule = sendRawGet("/api/test/business-rule", token, "text/plain");
        assertEquals(422, businessRule.statusCode());
        assertJsonContentType(businessRule);
        JsonNode businessRuleJson = objectMapper.readTree(businessRule.body());
        assertEquals("OVERPAYMENT", businessRuleJson.get("code").asText());
        assertEquals("Nộp vượt số còn nợ", businessRuleJson.get("message").asText());
        assertFalse(businessRuleJson.has("status"));

        HttpResponse<String> unauthorized = sendRawGet("/api/test/bad-credentials", token, "text/plain");
        assertEquals(401, unauthorized.statusCode());
        assertJsonContentType(unauthorized);
        JsonNode unauthorizedJson = objectMapper.readTree(unauthorized.body());
        assertEquals("BAD_CREDENTIALS", unauthorizedJson.get("code").asText());
        assertEquals("Sai tên đăng nhập hoặc mật khẩu", unauthorizedJson.get("message").asText());
        assertFalse(unauthorizedJson.has("status"));

        HttpResponse<String> conflict = sendRawGet("/api/test/conflict-default", token, "text/plain");
        assertEquals(409, conflict.statusCode());
        assertJsonContentType(conflict);
        JsonNode conflictJson = objectMapper.readTree(conflict.body());
        assertEquals("CONFLICT", conflictJson.get("code").asText());
        assertEquals("Tên đăng nhập đã tồn tại", conflictJson.get("message").asText());
        assertFalse(conflictJson.has("status"));
    }

    @Test
    void validationErrorUnderTextPlainAcceptPreservesFieldErrorsAndJson() throws Exception {
        UserAccount staff = testUsers.create("b1_val", Role.STAFF, AccountStatus.ACTIVE, false);
        String token = testUsers.tokenFor(staff);

        HttpResponse<String> response = sendRawRequest(
                "POST",
                "/api/test/validate",
                token,
                "text/plain",
                "{\"name\":\"\",\"qty\":0}"
        );

        assertEquals(400, response.statusCode());
        assertJsonContentType(response);
        JsonNode json = objectMapper.readTree(response.body());
        assertEquals("VALIDATION_ERROR", json.get("code").asText());
        assertEquals("Dữ liệu không hợp lệ", json.get("message").asText());
        assertFalse(json.has("status"));
        Set<String> fields = new HashSet<>();
        for (JsonNode item : json.get("errors")) {
            fields.add(item.get("field").asText());
        }
        assertEquals(Set.of("name", "qty"), fields);
    }

    @Test
    void framework405And404UnderTextPlainAcceptReturnJsonAndHeaders() throws Exception {
        UserAccount staff = testUsers.create("b1_fw", Role.STAFF, AccountStatus.ACTIVE, false);
        String token = testUsers.tokenFor(staff);

        HttpResponse<String> methodNotAllowed = sendRawRequest("DELETE", "/api/me", token, "text/plain", null);
        assertEquals(405, methodNotAllowed.statusCode());
        assertJsonContentType(methodNotAllowed);
        String allow = methodNotAllowed.headers().firstValue("Allow").orElse("");
        assertTrue(allow.contains("GET"), "Expected Allow header containing GET, got: " + allow);
        JsonNode mnaJson = objectMapper.readTree(methodNotAllowed.body());
        assertEquals("VALIDATION_ERROR", mnaJson.get("code").asText());
        assertEquals("Dữ liệu không hợp lệ", mnaJson.get("message").asText());
        assertFalse(mnaJson.has("status"));

        HttpResponse<String> missingRoute = sendRawGet("/api/does-not-exist", token, "text/plain");
        assertEquals(404, missingRoute.statusCode());
        assertJsonContentType(missingRoute);
        JsonNode missingJson = objectMapper.readTree(missingRoute.body());
        assertEquals("NOT_FOUND", missingJson.get("code").asText());
        assertEquals("Không tìm thấy tài nguyên", missingJson.get("message").asText());
        assertFalse(missingJson.has("status"));
    }

    @Test
    void identityControllersRejectNonJsonAcceptBeforeRunning() throws Exception {
        UserAccount user = testUsers.create("b3_login", Role.STAFF, AccountStatus.ACTIVE, true);
        String token = testUsers.tokenFor(user);

        HttpResponse<String> validLogin = sendRawRequest(
                "POST",
                "/api/auth/login",
                null,
                "text/plain",
                "{\"username\":\"b3_login\",\"password\":\"" + TestUsers.DEFAULT_PASSWORD + "\"}"
        );
        assertEquals(406, validLogin.statusCode());
        assertJsonContentType(validLogin);
        JsonNode validLoginJson = objectMapper.readTree(validLogin.body());
        assertEquals("VALIDATION_ERROR", validLoginJson.get("code").asText());
        assertEquals("Dữ liệu không hợp lệ", validLoginJson.get("message").asText());
        assertFalse(validLoginJson.has("status"));
        assertNull(userAccountRepository.findById(user.getId()).orElseThrow().getLastLoginAt());

        HttpResponse<String> wrongPassword = sendRawRequest(
                "POST",
                "/api/auth/login",
                null,
                "text/plain",
                "{\"username\":\"b3_login\",\"password\":\"WrongPass9\"}"
        );
        assertEquals(406, wrongPassword.statusCode());
        assertJsonContentType(wrongPassword);
        assertEquals("VALIDATION_ERROR", objectMapper.readTree(wrongPassword.body()).get("code").asText());

        HttpResponse<String> blankLogin = sendRawRequest(
                "POST",
                "/api/auth/login",
                null,
                "text/plain",
                "{\"username\":\"\",\"password\":\"\"}"
        );
        assertEquals(406, blankLogin.statusCode());
        assertJsonContentType(blankLogin);
        assertEquals("VALIDATION_ERROR", objectMapper.readTree(blankLogin.body()).get("code").asText());

        HttpResponse<String> changePwValid = sendRawRequest(
                "PUT",
                "/api/me/password",
                token,
                "text/plain",
                "{\"currentPassword\":\"" + TestUsers.DEFAULT_PASSWORD + "\",\"newPassword\":\"BrandNew1\"}"
        );
        assertEquals(406, changePwValid.statusCode());
        assertJsonContentType(changePwValid);
        assertEquals("VALIDATION_ERROR", objectMapper.readTree(changePwValid.body()).get("code").asText());
        assertTrue(userAccountRepository.findById(user.getId()).orElseThrow().isMustChangePassword());

        HttpResponse<String> changePwWrong = sendRawRequest(
                "PUT",
                "/api/me/password",
                token,
                "text/plain",
                "{\"currentPassword\":\"Wrong123\",\"newPassword\":\"BrandNew1\"}"
        );
        assertEquals(406, changePwWrong.statusCode());
        assertJsonContentType(changePwWrong);
        assertEquals("VALIDATION_ERROR", objectMapper.readTree(changePwWrong.body()).get("code").asText());
    }

    @Test
    void identityControllersStillWorkForNormalAcceptHeaders() throws Exception {
        UserAccount user = testUsers.create("b3_normal", Role.STAFF, AccountStatus.ACTIVE, false);
        String token = testUsers.tokenFor(user);
        String oldToken = new JwtService(jwtProperties, Clock.offset(clock, Duration.ofMinutes(-1)))
                .issue(user)
                .token();

        for (String accept : new String[]{"*/*", "application/json"}) {
            HttpResponse<String> loginOk = sendRawRequest(
                    "POST",
                    "/api/auth/login",
                    null,
                    accept,
                    "{\"username\":\"b3_normal\",\"password\":\"" + TestUsers.DEFAULT_PASSWORD + "\"}"
            );
            assertEquals(200, loginOk.statusCode());
            assertJsonContentType(loginOk);
            assertFalse(objectMapper.readTree(loginOk.body()).get("token").asText().isEmpty());
        }

        HttpResponse<String> wrongPw = sendRawRequest(
                "POST",
                "/api/auth/login",
                null,
                "application/json",
                "{\"username\":\"b3_normal\",\"password\":\"WrongPass9\"}"
        );
        assertEquals(401, wrongPw.statusCode());
        assertEquals("BAD_CREDENTIALS", objectMapper.readTree(wrongPw.body()).get("code").asText());

        HttpResponse<String> blankLogin = sendRawRequest(
                "POST",
                "/api/auth/login",
                null,
                "application/json",
                "{\"username\":\"\",\"password\":\"\"}"
        );
        assertEquals(400, blankLogin.statusCode());
        Set<String> fields = new HashSet<>();
        for (JsonNode item : objectMapper.readTree(blankLogin.body()).get("errors")) {
            fields.add(item.get("field").asText());
        }
        assertEquals(Set.of("username", "password"), fields);

        HttpResponse<String> wrongCurrent = sendRawRequest(
                "PUT",
                "/api/me/password",
                token,
                "application/json",
                "{\"currentPassword\":\"Wrong123\",\"newPassword\":\"NewPass123\"}"
        );
        assertEquals(422, wrongCurrent.statusCode());
        assertEquals("WRONG_CURRENT_PASSWORD", objectMapper.readTree(wrongCurrent.body()).get("code").asText());

        HttpResponse<String> changePwWildcard = sendRawRequest(
                "PUT",
                "/api/me/password",
                token,
                "*/*",
                "{\"currentPassword\":\"" + TestUsers.DEFAULT_PASSWORD + "\",\"newPassword\":\"NewPass123\"}"
        );
        assertEquals(200, changePwWildcard.statusCode());
        assertJsonContentType(changePwWildcard);
        JsonNode changePwWildcardJson = objectMapper.readTree(changePwWildcard.body());
        String freshToken = changePwWildcardJson.get("token").asText();
        assertFalse(freshToken.isEmpty());
        assertFalse(changePwWildcardJson.get("expiresAt").asText().isEmpty());
        assertEquals("b3_normal", changePwWildcardJson.get("user").get("username").asText());
        assertFalse(changePwWildcardJson.get("user").get("mustChangePassword").asBoolean());

        HttpResponse<String> revokedOldToken = sendRawGet("/api/me", oldToken, "application/json");
        assertEquals(401, revokedOldToken.statusCode());
        assertJsonContentType(revokedOldToken);
        JsonNode revokedJson = objectMapper.readTree(revokedOldToken.body());
        assertEquals("UNAUTHORIZED", revokedJson.get("code").asText());
        assertEquals("Phiên đăng nhập không hợp lệ hoặc đã hết hạn", revokedJson.get("message").asText());
        assertFalse(revokedJson.has("status"));

        HttpResponse<String> changePwJson = sendRawRequest(
                "PUT",
                "/api/me/password",
                freshToken,
                "application/json",
                "{\"currentPassword\":\"NewPass123\",\"newPassword\":\"NewPass456\"}"
        );
        assertEquals(200, changePwJson.statusCode());
        assertJsonContentType(changePwJson);
        JsonNode changePwJsonBody = objectMapper.readTree(changePwJson.body());
        assertFalse(changePwJsonBody.get("token").asText().isEmpty());
        assertFalse(changePwJsonBody.get("expiresAt").asText().isEmpty());
    }

    private void assertJsonContentType(HttpResponse<String> response) {
        String contentType = response.headers().firstValue("Content-Type").orElse("");
        assertTrue(
                contentType.toLowerCase().startsWith("application/json"),
                "Expected application/json Content-Type, got: " + contentType
        );
    }

    private HttpResponse<String> sendRawGet(String rawPath, String token, String accept) throws Exception {
        return sendRawRequest("GET", rawPath, token, accept, null);
    }

    private HttpResponse<String> sendRawRequest(
            String method,
            String rawPath,
            String token,
            String accept,
            String jsonBody
    ) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create("http://127.0.0.1:" + port + rawPath));
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        if (accept != null) {
            builder.header("Accept", accept);
        }
        if (jsonBody != null) {
            builder.header("Content-Type", "application/json");
            builder.method(method, HttpRequest.BodyPublishers.ofString(jsonBody));
        } else {
            builder.method(method, HttpRequest.BodyPublishers.noBody());
        }
        return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }
}
