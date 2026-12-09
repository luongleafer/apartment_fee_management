package com.bluemoon.common.security;

public record CurrentUser(Long id, String username, String role, boolean mustChangePassword) {
}
