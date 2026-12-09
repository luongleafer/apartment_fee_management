package com.bluemoon.identity.security;

import com.bluemoon.common.exception.ApiErrorWriter;
import com.bluemoon.common.security.CurrentUser;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

public class MustChangePasswordFilter extends OncePerRequestFilter {

    private final ApiErrorWriter apiErrorWriter;

    public MustChangePasswordFilter(ApiErrorWriter apiErrorWriter) {
        this.apiErrorWriter = apiErrorWriter;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null
                && auth.getPrincipal() instanceof CurrentUser user
                && user.mustChangePassword()
                && !isAllowed(request)) {
            apiErrorWriter.write(
                    response,
                    HttpStatus.FORBIDDEN,
                    "PASSWORD_CHANGE_REQUIRED",
                    "Bạn cần đổi mật khẩu trước khi tiếp tục"
            );
            return;
        }
        filterChain.doFilter(request, response);
    }

    private static boolean isAllowed(HttpServletRequest request) {
        String path = requestPath(request);
        String method = request.getMethod();
        if (path.equals("/api/auth") || path.startsWith("/api/auth/")) {
            return true;
        }
        if ("GET".equalsIgnoreCase(method) && "/api/me".equals(path)) {
            return true;
        }
        return "PUT".equalsIgnoreCase(method) && "/api/me/password".equals(path);
    }

    private static String requestPath(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (contextPath != null && !contextPath.isEmpty() && uri.startsWith(contextPath)) {
            return uri.substring(contextPath.length());
        }
        return uri;
    }
}
