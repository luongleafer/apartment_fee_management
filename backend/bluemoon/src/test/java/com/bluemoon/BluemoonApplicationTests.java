package com.bluemoon;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.ActiveProfiles;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
class BluemoonApplicationTests {

    @Autowired
    private Clock clock;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ApplicationContext applicationContext;

    @Test
    void contextLoads() {
    }

    @Test
    void clockUsesVietnamTimeZone() {
        assertEquals(ZoneId.of("Asia/Ho_Chi_Minh"), clock.getZone());
    }

    @Test
    void localDateTimeSerializesToSecondsFormat() throws Exception {
        assertEquals(
                "\"2026-12-09T10:15:00\"",
                objectMapper.writeValueAsString(LocalDateTime.of(2026, 12, 9, 10, 15, 0))
        );
        assertEquals(
                "\"2026-12-09T10:15:30\"",
                objectMapper.writeValueAsString(LocalDateTime.of(2026, 12, 9, 10, 15, 30, 123_456_789))
        );
    }

    @Test
    void noDefaultInMemoryUserDetailsService() {
        assertTrue(applicationContext.getBeansOfType(UserDetailsService.class).isEmpty());
    }
}
