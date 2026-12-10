package com.bluemoon.identity.security;

import jakarta.servlet.http.HttpServletRequest;

/** Path of the request relative to the application context, taken from the request URI. */
final class RequestPaths {

    private RequestPaths() {
    }

    static String pathWithinApplication(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (contextPath != null && !contextPath.isEmpty() && uri.startsWith(contextPath)) {
            return uri.substring(contextPath.length());
        }
        return uri;
    }
}
