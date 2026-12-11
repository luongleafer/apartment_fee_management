package com.bluemoon.identity;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;

import com.bluemoon.identity.entity.AccountStatus;
import com.bluemoon.identity.entity.Role;
import com.bluemoon.identity.entity.UserAccount;
import com.bluemoon.identity.repository.UserAccountRepository;
import com.bluemoon.identity.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** A database failure while loading the account must surface as 500, never as 401 (which logs the user out). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AccountLookupFailureTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private UserAccountRepository repository;

    @Test
    void databaseFailureDuringAccountLookupReturns500() throws Exception {
        when(repository.findById(anyLong())).thenThrow(new DataAccessResourceFailureException("db down"));
        UserAccount unsaved = new UserAccount();
        unsaved.setId(42L);
        unsaved.setUsername("staff1");
        unsaved.setRole(Role.STAFF);
        unsaved.setStatus(AccountStatus.ACTIVE);
        String token = jwtService.issue(unsaved).token();

        mockMvc.perform(get("/api/test/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.message").value("Đã có lỗi xảy ra, vui lòng thử lại sau"))
                .andExpect(content().string(not(containsString("DataAccess"))))
                .andExpect(content().string(not(containsString("db down"))));
    }
}
