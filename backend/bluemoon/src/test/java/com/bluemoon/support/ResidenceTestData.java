package com.bluemoon.support;

import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cleans all residence tables in foreign-key order for non-transactional integration tests.
 */
@Component
@Profile("test")
public class ResidenceTestData {

    private final JdbcTemplate jdbcTemplate;

    public ResidenceTestData(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public void clean() {
        jdbcTemplate.update("DELETE FROM temp_absence");
        jdbcTemplate.update("DELETE FROM temp_residence");
        jdbcTemplate.update("DELETE FROM residence_change");
        jdbcTemplate.update("DELETE FROM apartment_owner");
        jdbcTemplate.update("DELETE FROM resident");
        jdbcTemplate.update("DELETE FROM household");
        jdbcTemplate.update("DELETE FROM apartment");
    }
}
