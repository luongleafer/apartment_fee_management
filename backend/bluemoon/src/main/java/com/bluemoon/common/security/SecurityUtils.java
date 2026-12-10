package com.bluemoon.common.security;

import com.bluemoon.common.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Access to the current user from services and controllers. Use {@link #currentUserId()} instead of
 * taking a user id from the request body. Throws 401 {@code UNAUTHORIZED} when there is no authenticated
 * {@link CurrentUser} (anonymous request or a test principal of another type).
 */
public final class SecurityUtils {

    private SecurityUtils() {
    }

    public static CurrentUser currentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof CurrentUser user) {
            return user;
        }
        throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Bạn cần đăng nhập");
    }

    public static Long currentUserId() {
        return currentUser().id();
    }
}
