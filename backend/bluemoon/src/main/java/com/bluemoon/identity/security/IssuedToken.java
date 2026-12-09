package com.bluemoon.identity.security;

import java.time.LocalDateTime;

public record IssuedToken(String token, LocalDateTime expiresAt) {
}
