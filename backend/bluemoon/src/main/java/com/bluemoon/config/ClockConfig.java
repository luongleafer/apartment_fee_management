package com.bluemoon.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

/**
 * The single source of "now": a {@link Clock} in {@code Asia/Ho_Chi_Minh}. Inject it and call
 * {@code LocalDateTime.now(clock)} instead of {@code LocalDateTime.now()}, so business times are Vietnam time
 * whatever the server zone is, and tests can use a fixed clock.
 */
@Configuration
public class ClockConfig {

    private static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    @Bean
    public Clock clock() {
        return Clock.system(VIETNAM_ZONE);
    }
}
