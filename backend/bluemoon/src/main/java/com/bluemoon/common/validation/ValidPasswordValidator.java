package com.bluemoon.common.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

/**
 * Checks the {@link ValidPassword} rule. The limit is 72 <em>bytes</em>, not characters: BCrypt only
 * reads the first 72 bytes and Vietnamese letters with diacritics take 2-3 bytes each.
 * <p>The static helpers are reused outside bean validation: {@code AdminBootstrap} validates the initial admin
 * password with {@link #isValidPassword(String)}, and login / password change use {@link #exceedsMaxBytes(String)}
 * to refuse a long password before it reaches {@code PasswordEncoder.matches}, which would silently truncate it.
 */
public class ValidPasswordValidator implements ConstraintValidator<ValidPassword, String> {

    public static final int MAX_BCRYPT_BYTES = 72;

    private static final Pattern PASSWORD_PATTERN = Pattern.compile("^(?=.*\\p{L})(?=.*\\d).{8,}$");

    private boolean optional;

    @Override
    public void initialize(ValidPassword constraintAnnotation) {
        this.optional = constraintAnnotation.optional();
    }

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
        if (value == null) {
            return optional;
        }
        return isValidPassword(value);
    }
}
