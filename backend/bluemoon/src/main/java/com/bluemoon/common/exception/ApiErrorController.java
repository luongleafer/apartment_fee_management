package com.bluemoon.common.exception;

import io.swagger.v3.oas.annotations.Hidden;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.web.servlet.error.ErrorController;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;

/**
 * Error path 3 of 3: the servlet container's {@code /error} dispatch (errors raised outside MVC and
 * outside the security filters, e.g. an exception escaping a filter). Replaces Boot's default error controller,
 * whose body has {@code status}/{@code path} fields that break the API error contract.
 * <p>{@code SecurityConfig} permits {@code DispatcherType.ERROR}, so an error never turns into a 401 here.
 */
@Hidden
@RestController
@RequestMapping("${server.error.path:${error.path:/error}}")
public class ApiErrorController implements ErrorController {

    private final ApiErrorWriter apiErrorWriter;

    public ApiErrorController(ApiErrorWriter apiErrorWriter) {
        this.apiErrorWriter = apiErrorWriter;
    }

    @RequestMapping
    @PreAuthorize("permitAll()")
    public void handleError(HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (request.getDispatcherType() != DispatcherType.ERROR) {
            apiErrorWriter.write(response, HttpStatus.NOT_FOUND, "NOT_FOUND", "Không tìm thấy tài nguyên");
            return;
        }

        Object statusAttr = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
        if (statusAttr == null) {
            apiErrorWriter.write(response, HttpStatus.NOT_FOUND, "NOT_FOUND", "Không tìm thấy tài nguyên");
            return;
        }

        HttpStatus status = resolveStatus(statusAttr);
        if (status.is5xxServerError()) {
            apiErrorWriter.write(
                    response,
                    status,
                    "INTERNAL_ERROR",
                    "Đã có lỗi xảy ra, vui lòng thử lại sau"
            );
            return;
        }
        if (status == HttpStatus.NOT_FOUND) {
            apiErrorWriter.write(response, status, "NOT_FOUND", "Không tìm thấy tài nguyên");
            return;
        }
        if (status.is4xxClientError()) {
            apiErrorWriter.write(response, status, "VALIDATION_ERROR", "Dữ liệu không hợp lệ");
            return;
        }
        apiErrorWriter.write(
                response,
                HttpStatus.INTERNAL_SERVER_ERROR,
                "INTERNAL_ERROR",
                "Đã có lỗi xảy ra, vui lòng thử lại sau"
        );
    }

    private static HttpStatus resolveStatus(Object statusAttr) {
        if (statusAttr instanceof Integer code) {
            HttpStatus resolved = HttpStatus.resolve(code);
            if (resolved != null) {
                return resolved;
            }
        }
        try {
            HttpStatus resolved = HttpStatus.resolve(Integer.parseInt(statusAttr.toString()));
            if (resolved != null) {
                return resolved;
            }
        } catch (NumberFormatException ignored) {
            // Fall through to 500
        }
        return HttpStatus.INTERNAL_SERVER_ERROR;
    }
}
