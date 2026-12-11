package com.bluemoon.architecture;

import com.bluemoon.identity.controller.AuthController;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.lang.reflect.Method;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
class PreAuthorizeCoverageTest {

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping handlerMapping;

    @Test
    void everyBluemoonEndpointExceptLoginHasPreAuthorize() {
        List<HandlerMethod> bluemoonHandlers = handlerMapping.getHandlerMethods().values().stream()
                .filter(this::isBluemoonHandler)
                .toList();
        assertFalse(bluemoonHandlers.isEmpty(), "Expected at least one com.bluemoon handler to be scanned");

        List<String> violations = bluemoonHandlers.stream()
                .filter(hm -> !isAllowedPublicLogin(hm))
                .filter(hm -> !hasPreAuthorize(hm))
                .map(hm -> hm.getBeanType().getName() + "#" + hm.getMethod().getName())
                .sorted()
                .toList();

        assertTrue(
                violations.isEmpty(),
                () -> "Endpoints missing @PreAuthorize: " + String.join(", ", violations)
        );
    }

    private boolean isBluemoonHandler(HandlerMethod handlerMethod) {
        String pkg = handlerMethod.getBeanType().getPackageName();
        return pkg.equals("com.bluemoon") || pkg.startsWith("com.bluemoon.");
    }

    private boolean isAllowedPublicLogin(HandlerMethod handlerMethod) {
        return handlerMethod.getBeanType().equals(AuthController.class)
                && handlerMethod.getMethod().getName().equals("login");
    }

    private boolean hasPreAuthorize(HandlerMethod handlerMethod) {
        Method method = handlerMethod.getMethod();
        Class<?> beanType = handlerMethod.getBeanType();
        return AnnotatedElementUtils.hasAnnotation(method, PreAuthorize.class)
                || AnnotatedElementUtils.hasAnnotation(beanType, PreAuthorize.class);
    }
}
