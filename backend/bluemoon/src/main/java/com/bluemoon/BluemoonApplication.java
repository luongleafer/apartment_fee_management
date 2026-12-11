package com.bluemoon;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Entry point of the BlueMoon API (modular monolith, see docs/knowledge-base/02-architecture.md).
 * <p>{@code UserDetailsServiceAutoConfiguration} is excluded so Boot does not create an in-memory user with a
 * generated password: authentication is only done by {@code JwtAuthenticationFilter} against {@code user_account}.
 */
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
@ConfigurationPropertiesScan
public class BluemoonApplication {

    public static void main(String[] args) {
        SpringApplication.run(BluemoonApplication.class, args);
    }
}
