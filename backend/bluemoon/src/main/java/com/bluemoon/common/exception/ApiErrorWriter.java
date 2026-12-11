package com.bluemoon.common.exception;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Error path 2 of 3: writes an {@link ApiError} directly to the response, for code that runs outside
 * Spring MVC (security filters, authentication entry point, access denied handler, firewall rejection).
 * <p>It only sets status, content type and body. It deliberately does not call {@code reset()},
 * {@code resetBuffer()} or {@code sendError()}: those would drop the CORS headers that {@code CorsFilter} has already
 * added, and the browser would then hide the error from the frontend.
 */
@Component
public class ApiErrorWriter {

    private final ObjectMapper objectMapper;
    private final Clock clock;

    public ApiErrorWriter(ObjectMapper objectMapper, Clock clock) {
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    public void write(HttpServletResponse response, HttpStatus status, String code, String message) throws IOException {
        response.setStatus(status.value());
        response.setContentType("application/json;charset=UTF-8");
        ApiError body = new ApiError(
                code,
                message,
                List.of(),
                LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS)
        );
        objectMapper.writeValue(response.getWriter(), body);
    }
}
