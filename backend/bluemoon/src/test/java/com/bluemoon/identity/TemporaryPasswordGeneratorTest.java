package com.bluemoon.identity;

import com.bluemoon.common.validation.ValidPasswordValidator;
import com.bluemoon.identity.service.TemporaryPasswordGenerator;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TemporaryPasswordGeneratorTest {

    private static final String ALLOWED_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789";
    private static final String AMBIGUOUS_CHARS = "0Oo1Il";

    private final TemporaryPasswordGenerator generator = new TemporaryPasswordGenerator();

    @Test
    void generates1000ValidDistinctPasswords() {
        Set<String> seen = new HashSet<>();

        for (int i = 0; i < 1000; i++) {
            String password = generator.generate();
            assertEquals(12, password.length(), "Password length must be 12");

            boolean hasUpper = false;
            boolean hasLower = false;
            boolean hasDigit = false;
            for (int j = 0; j < password.length(); j++) {
                char c = password.charAt(j);
                assertTrue(ALLOWED_CHARS.indexOf(c) >= 0, "Unexpected character: " + c);
                assertFalse(AMBIGUOUS_CHARS.indexOf(c) >= 0, "Ambiguous character: " + c);
                if (c >= 'A' && c <= 'Z') {
                    hasUpper = true;
                } else if (c >= 'a' && c <= 'z') {
                    hasLower = true;
                } else if (c >= '0' && c <= '9') {
                    hasDigit = true;
                }
            }

            assertTrue(hasUpper, "Must contain at least one uppercase letter");
            assertTrue(hasLower, "Must contain at least one lowercase letter");
            assertTrue(hasDigit, "Must contain at least one digit");
            assertTrue(ValidPasswordValidator.isValidPassword(password), "Must pass ValidPasswordValidator");
            seen.add(password);
        }

        assertEquals(1000, seen.size(), "All 1000 generated passwords must be distinct");
    }
}
