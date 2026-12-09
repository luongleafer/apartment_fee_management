package com.bluemoon.identity;

import com.bluemoon.common.exception.ApiException;
import com.bluemoon.identity.dto.LoginRequest;
import com.bluemoon.identity.repository.UserAccountRepository;
import com.bluemoon.identity.security.JwtService;
import com.bluemoon.identity.service.AuthService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.ZoneId;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthServiceTest {

    @Test
    void unknownUserStillRunsPasswordEncoderMatches() {
        UserAccountRepository repo = mock(UserAccountRepository.class);
        when(repo.findByUsername("ghost")).thenReturn(Optional.empty());
        PasswordEncoder encoder = spy(new BCryptPasswordEncoder());
        JwtService jwtService = mock(JwtService.class);

        AuthService authService = new AuthService(repo, encoder, jwtService, Clock.system(ZoneId.of("Asia/Ho_Chi_Minh")));

        ApiException ex = assertThrows(
                ApiException.class,
                () -> authService.login(new LoginRequest("ghost", "SomePass1"))
        );

        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatus());
        assertEquals("BAD_CREDENTIALS", ex.getCode());
        verify(encoder).matches(eq("SomePass1"), anyString());
    }

    @Test
    void over72BytePasswordSkipsPasswordEncoderMatches() {
        UserAccountRepository repo = mock(UserAccountRepository.class);
        PasswordEncoder encoder = spy(new BCryptPasswordEncoder());
        JwtService jwtService = mock(JwtService.class);

        AuthService authService = new AuthService(repo, encoder, jwtService, Clock.system(ZoneId.of("Asia/Ho_Chi_Minh")));
        String over72 = "a1" + "x".repeat(71);

        ApiException ex = assertThrows(
                ApiException.class,
                () -> authService.login(new LoginRequest("anyone", over72))
        );

        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatus());
        assertEquals("BAD_CREDENTIALS", ex.getCode());
        verify(encoder, never()).matches(any(), any());
    }
}
