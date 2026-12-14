package com.bluemoon.support;

import com.bluemoon.common.exception.ApiException;
import com.bluemoon.common.exception.BusinessRuleException;
import com.bluemoon.common.exception.ConflictException;
import com.bluemoon.common.exception.FieldErrorItem;
import com.bluemoon.common.exception.NotFoundException;
import com.bluemoon.common.exception.RequestValidationException;
import com.bluemoon.common.security.CurrentUser;
import com.bluemoon.common.security.SecurityUtils;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@Profile("test")
@RequestMapping("/api/test")
public class TestProbeController {

    public record ProbeBody(@NotBlank String name, @Min(1) int qty) {
    }

    @GetMapping("/not-found")
    @PreAuthorize("permitAll()")
    public void notFound() {
        throw new NotFoundException("Không tìm thấy căn hộ");
    }

    @GetMapping("/business-rule")
    @PreAuthorize("permitAll()")
    public void businessRule() {
        throw new BusinessRuleException("OVERPAYMENT", "Nộp vượt số còn nợ");
    }

    @GetMapping("/boom")
    @PreAuthorize("permitAll()")
    public void boom() {
        throw new RuntimeException("boom");
    }

    @PostMapping("/validate")
    @PreAuthorize("permitAll()")
    public ProbeBody validate(@Valid @RequestBody ProbeBody body) {
        return body;
    }

    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    public CurrentUser me() {
        return SecurityUtils.currentUser();
    }

    @GetMapping("/admin-only")
    @PreAuthorize("hasRole('ADMIN')")
    public String adminOnly() {
        return "ok";
    }

    @GetMapping("/service-unavailable")
    @PreAuthorize("permitAll()")
    public void serviceUnavailable() {
        throw new ErrorResponseException(HttpStatus.SERVICE_UNAVAILABLE);
    }

    @GetMapping("/framework-not-found")
    @PreAuthorize("permitAll()")
    public void frameworkNotFound() {
        throw new ErrorResponseException(HttpStatus.NOT_FOUND);
    }

    @GetMapping("/conflict-default")
    @PreAuthorize("permitAll()")
    public void conflictDefault() {
        throw new ConflictException("Tên đăng nhập đã tồn tại");
    }

    @GetMapping("/conflict-custom")
    @PreAuthorize("permitAll()")
    public void conflictCustom() {
        throw new ConflictException("PERIOD_ALREADY_PUBLISHED", "Đợt thu đã phát hành");
    }

    @GetMapping("/bad-credentials")
    @PreAuthorize("permitAll()")
    public void badCredentials() {
        throw new ApiException(HttpStatus.UNAUTHORIZED, "BAD_CREDENTIALS", "Sai tên đăng nhập hoặc mật khẩu");
    }

    @GetMapping("/param")
    @PreAuthorize("permitAll()")
    public int param(@RequestParam int count) {
        return count;
    }

    @GetMapping("/request-validation")
    @PreAuthorize("permitAll()")
    public void requestValidation() {
        throw new RequestValidationException(List.of(
                new FieldErrorItem("head.fullName", "Không được để trống")
        ));
    }
}
