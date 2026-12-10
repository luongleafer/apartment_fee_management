package com.bluemoon.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * {@code app.cors.allowed-origins}: origins of the frontend allowed by CORS (default {@code http://localhost:3000}).
 */
@ConfigurationProperties("app.cors")
public record CorsProperties(List<String> allowedOrigins) {
}
