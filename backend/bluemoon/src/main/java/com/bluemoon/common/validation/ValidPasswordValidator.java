package com.bluemoon.common.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

public class ValidPasswordValidator implements ConstraintValidator<ValidPassword, String> {

    public static final int MAX_BCRYPT_BYTES = 72;

    private static final Pattern PASSWORD_PATTERN = Pattern.compile("^(?=.*\\p{L})(?=.*\\d).{8,}$");

    public static boolean exceedsMaxBytes(String value) {
        return value != null && value.getBytes(StandardCharsets.UTF_8).length > MAX_BCRYPT_BYTES;
    }

    public static boolean isValidPassword(String value) {
        return value != null
                && !exceedsMaxBytes(value)
                && PASSWORD_PATTERN.matcher(value).matches();
    }

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        return isValidPassword(value);
    }
}
