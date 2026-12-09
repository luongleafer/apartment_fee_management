package com.bluemoon.common;

import com.bluemoon.identity.entity.AccountStatus;
import com.bluemoon.identity.entity.Role;
import com.bluemoon.identity.entity.UserAccount;
import com.bluemoon.identity.repository.UserAccountRepository;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
        JsonNode json = objectMapper.readTree(response.body());
        assertEquals("VALIDATION_ERROR", json.get("code").asText());
        assertEquals("Dữ liệu không hợp lệ", json.get("message").asText());
        assertFalse(json.has("status"));
    }

    private HttpResponse<String> sendRawGet(String rawPath, String token, String accept) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("http://127.0.0.1:" + port + rawPath))
                .header("Authorization", "Bearer " + token)
                .header("Accept", accept)
                .GET()
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
