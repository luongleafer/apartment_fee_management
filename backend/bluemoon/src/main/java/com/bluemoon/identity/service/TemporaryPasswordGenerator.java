package com.bluemoon.identity.service;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Generates 12-character temporary passwords using {@link SecureRandom} (ADR 0010), omitting visually
 * ambiguous characters ({@code 0, O, o, 1, I, l}) and guaranteeing at least one uppercase letter,
 * one lowercase letter, and one digit.
 */
@Component
public class TemporaryPasswordGenerator {

    private static final String UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final String LOWER = "abcdefghijkmnpqrstuvwxyz";
    private static final String DIGITS = "23456789";
    private static final String ALL = UPPER + LOWER + DIGITS;
    private static final int LENGTH = 12;

    private final SecureRandom secureRandom = new SecureRandom();

    public String generate() {
        List<Character> chars = new ArrayList<>(LENGTH);
        chars.add(randomChar(UPPER));
        chars.add(randomChar(LOWER));
        chars.add(randomChar(DIGITS));
        for (int i = 3; i < LENGTH; i++) {
            chars.add(randomChar(ALL));
        }
        Collections.shuffle(chars, secureRandom);

        StringBuilder result = new StringBuilder(LENGTH);
        for (char c : chars) {
            result.append(c);
        }
        return result.toString();
    }

    private char randomChar(String alphabet) {
        return alphabet.charAt(secureRandom.nextInt(alphabet.length()));
    }
}
