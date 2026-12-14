package com.bluemoon.common.exception;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.ErrorResponse;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.async.AsyncRequestTimeoutException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.io.IOException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * Error path 1 of 3: exceptions thrown inside Spring MVC (controllers, argument binding, validation,
 * {@code @PreAuthorize}). Maps each to an {@link ApiError}.
 * <ul>
 *   <li>{@link ApiException} and subclasses: their own status and code.</li>
 *   <li>Validation and unreadable bodies: 400 {@code VALIDATION_ERROR}.</li>
 *   <li>{@code AccessDeniedException} from {@code @PreAuthorize}: 403 {@code FORBIDDEN} (must not fall into the 500 handler).</li>
 *   <li>Other framework errors ({@code ErrorResponse}): their own status, 404 as {@code NOT_FOUND}, other 4xx as
 *       {@code VALIDATION_ERROR}, 5xx as {@code INTERNAL_ERROR}.</li>
 *   <li>Anything else: logged with stack trace, 500 {@code INTERNAL_ERROR} without details.</li>
 * </ul>
 * Path 2 is {@link ApiErrorWriter} (filters and security entry points), path 3 is {@link ApiErrorController}
 * (container error dispatch).
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private final Clock clock;
    private final ApiErrorWriter apiErrorWriter;

    public GlobalExceptionHandler(Clock clock, ApiErrorWriter apiErrorWriter) {
        this.clock = clock;
        this.apiErrorWriter = apiErrorWriter;
    }

    @ExceptionHandler(RequestValidationException.class)
    public ResponseEntity<ApiError> handleRequestValidation(RequestValidationException ex) {
        return build(ex.getStatus(), ex.getCode(), ex.getMessage(), ex.getErrors());
    }

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ApiError> handleApiException(ApiException ex) {
        return build(ex.getStatus(), ex.getCode(), ex.getMessage(), List.of());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleMethodArgumentNotValid(MethodArgumentNotValidException ex) {
        List<FieldErrorItem> errors = ex.getBindingResult().getFieldErrors().stream()
                .map(this::toFieldErrorItem)
                .toList();
        return build(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Dữ liệu không hợp lệ", errors);
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ApiError> handleHandlerMethodValidation(HandlerMethodValidationException ex) {
        List<FieldErrorItem> errors = new ArrayList<>();
        ex.getParameterValidationResults().forEach(result -> {
            String paramName = result.getMethodParameter().getParameterName();
            String field = paramName != null ? paramName : "";
            result.getResolvableErrors().forEach(err -> {
                String message = err.getDefaultMessage() != null ? err.getDefaultMessage() : "Giá trị không hợp lệ";
                errors.add(new FieldErrorItem(field, message));
            });
        });
        return build(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Dữ liệu không hợp lệ", errors);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiError> handleConstraintViolation(ConstraintViolationException ex) {
        List<FieldErrorItem> errors = ex.getConstraintViolations().stream()
                .map(this::toFieldErrorItem)
                .toList();
        return build(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Dữ liệu không hợp lệ", errors);
    }

    @ExceptionHandler({
            HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class
    })
    public ResponseEntity<ApiError> handleMalformedRequest(Exception ex) {
        return build(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Dữ liệu không hợp lệ", List.of());
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiError> handleAccessDenied(AccessDeniedException ex) {
        return build(HttpStatus.FORBIDDEN, "FORBIDDEN", "Bạn không có quyền thực hiện thao tác này", List.of());
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ApiError> handleAuthentication(AuthenticationException ex) {
        return build(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Bạn cần đăng nhập", List.of());
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiError> handleNoResourceFound(NoResourceFoundException ex) {
        return build(HttpStatus.NOT_FOUND, "NOT_FOUND", "Không tìm thấy tài nguyên", List.of());
    }

    @ExceptionHandler(HttpMediaTypeNotAcceptableException.class)
    public void handleNotAcceptable(
            HttpMediaTypeNotAcceptableException ex,
            HttpServletResponse response
    ) throws IOException {
        log.warn("Framework error (406): {}", ex.getMessage());
        apiErrorWriter.write(response, HttpStatus.NOT_ACCEPTABLE, "VALIDATION_ERROR", "Dữ liệu không hợp lệ");
    }

    @ExceptionHandler({
            ErrorResponseException.class,
            HttpRequestMethodNotSupportedException.class,
            HttpMediaTypeNotSupportedException.class,
            ServletRequestBindingException.class,
            MissingServletRequestPartException.class,
            NoHandlerFoundException.class,
            AsyncRequestTimeoutException.class,
            MaxUploadSizeExceededException.class
    })
    public ResponseEntity<ApiError> handleErrorResponse(Exception ex) {
        return respondErrorResponse((ErrorResponse) ex, ex);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleUnexpected(Exception ex) {
        if (ex instanceof ErrorResponse errorResponse) {
            return respondErrorResponse(errorResponse, ex);
        }
        log.error("Unhandled exception", ex);
        return build(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "INTERNAL_ERROR",
                "Đã có lỗi xảy ra, vui lòng thử lại sau",
                List.of()
        );
    }

    private ResponseEntity<ApiError> respondErrorResponse(ErrorResponse errorResponse, Exception ex) {
        HttpStatusCode status = errorResponse.getStatusCode();
        HttpHeaders headers = errorResponse.getHeaders();
        if (status.is5xxServerError()) {
            log.error("Framework server error ({})", status.value(), ex);
            return build(status, headers, "INTERNAL_ERROR", "Đã có lỗi xảy ra, vui lòng thử lại sau", List.of());
        }
        log.warn("Framework error ({}): {}", status.value(), ex.getMessage());
        if (status.value() == HttpStatus.NOT_FOUND.value()) {
            return build(status, headers, "NOT_FOUND", "Không tìm thấy tài nguyên", List.of());
        }
        return build(status, headers, "VALIDATION_ERROR", "Dữ liệu không hợp lệ", List.of());
    }

    private ResponseEntity<ApiError> build(HttpStatusCode status, String code, String message, List<FieldErrorItem> errors) {
        return build(status, HttpHeaders.EMPTY, code, message, errors);
    }

    private ResponseEntity<ApiError> build(
            HttpStatusCode status,
            HttpHeaders headers,
            String code,
            String message,
            List<FieldErrorItem> errors
    ) {
        ApiError body = new ApiError(
                code,
                message,
                errors,
                LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS)
        );
        return ResponseEntity.status(status)
                .headers(headers)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body);
    }

    private FieldErrorItem toFieldErrorItem(FieldError error) {
        String message = error.getDefaultMessage() != null ? error.getDefaultMessage() : "Giá trị không hợp lệ";
        return new FieldErrorItem(error.getField(), message);
    }

    private FieldErrorItem toFieldErrorItem(ConstraintViolation<?> violation) {
        String field = "";
        for (Path.Node node : violation.getPropertyPath()) {
            field = node.getName();
        }
        return new FieldErrorItem(field, violation.getMessage());
    }
}
