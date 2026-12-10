package com.bluemoon.config;

import com.fasterxml.jackson.datatype.jsr310.ser.LocalDateTimeSerializer;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.format.DateTimeFormatter;

/**
 * Serializes every {@code LocalDateTime} as {@code yyyy-MM-dd'T'HH:mm:ss} (no fraction of a second, no zone),
 * the date-time format of the API contract.
 */
@Configuration
public class JacksonConfig {

    private static final DateTimeFormatter LOCAL_DATE_TIME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    @Bean
    public Jackson2ObjectMapperBuilderCustomizer localDateTimeSerializerCustomizer() {
        return builder -> builder.serializers(new LocalDateTimeSerializer(LOCAL_DATE_TIME_FORMATTER));
    }
}
