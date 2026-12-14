package com.bluemoon.common;

import com.bluemoon.common.validation.ValidPassword;
import com.bluemoon.common.validation.ValidPasswordValidator;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ValidPasswordValidatorTest {

    private final ValidPasswordValidator validator = new ValidPasswordValidator();

    @Test
    void acceptsValidPasswords() {
        String exact72Ascii = "a1" + "x".repeat(70);
        assertEquals(72, exact72Ascii.getBytes(StandardCharsets.UTF_8).length);

        assertTrue(validator.isValid("abc12345", null));
        assertTrue(validator.isValid("Matkhau1", null));
        assertTrue(validator.isValid(exact72Ascii, null));
        assertTrue(ValidPasswordValidator.isValidPassword(exact72Ascii));
        assertFalse(ValidPasswordValidator.exceedsMaxBytes(exact72Ascii));
    }

    @Test
    void rejectsTooShortOrMissingLetterOrDigitOrBlank() {
        assertFalse(validator.isValid("abc1234", null));
        assertFalse(validator.isValid("abcdefgh", null));
        assertFalse(validator.isValid("12345678", null));
        assertFalse(validator.isValid(null, null));
        assertFalse(validator.isValid("", null));
    }

    @Test
    void rejectsPasswordsOver72Utf8Bytes() {
        String ascii73 = "a1" + "x".repeat(71);
        assertEquals(73, ascii73.getBytes(StandardCharsets.UTF_8).length);
        assertTrue(ValidPasswordValidator.exceedsMaxBytes(ascii73));
        assertFalse(validator.isValid(ascii73, null));

        // 64 characters in NFC, but 96 UTF-8 bytes because 'ậ' and 'ẩ' are 3 bytes each
        String vietnameseOver72Bytes = "Mậtkhẩu1".repeat(8);
        assertEquals(64, vietnameseOver72Bytes.length());
        assertEquals(96, vietnameseOver72Bytes.getBytes(StandardCharsets.UTF_8).length);
        assertTrue(ValidPasswordValidator.exceedsMaxBytes(vietnameseOver72Bytes));
        assertFalse(validator.isValid(vietnameseOver72Bytes, null));
    }

    @Test
    void optionalAcceptsNullButStillChecksValues() {
        record OptionalPasswordHolder(@ValidPassword(optional = true) String password) {
        }
        record RequiredPasswordHolder(@ValidPassword String password) {
        }

        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            Validator beanValidator = factory.getValidator();

            assertTrue(beanValidator.validate(new OptionalPasswordHolder(null)).isEmpty());
            assertFalse(beanValidator.validate(new OptionalPasswordHolder("abcdefgh")).isEmpty());
            assertTrue(beanValidator.validate(new OptionalPasswordHolder("Abcdefg1")).isEmpty());

            assertFalse(beanValidator.validate(new RequiredPasswordHolder(null)).isEmpty());
            assertTrue(beanValidator.validate(new RequiredPasswordHolder("Abcdefg1")).isEmpty());
        }
    }
}
