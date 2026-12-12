package com.bluemoon.config;

import com.bluemoon.common.exception.ApiErrorWriter;
import com.bluemoon.identity.repository.UserAccountRepository;
import com.bluemoon.identity.security.JwtAuthenticationFilter;
import com.bluemoon.identity.security.JwtService;
import com.bluemoon.identity.security.MustChangePasswordFilter;
import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.firewall.RequestRejectedHandler;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.time.Clock;
import java.util.List;

/**
 * Stateless JWT security. Request flow:
 * <pre>
 * CorsFilter -> JwtAuthenticationFilter -> MustChangePasswordFilter -> authorizeHttpRequests
 *            -> controller (@PreAuthorize) -> GlobalExceptionHandler on error
 * </pre>
 * <ul>
 *   <li>Only {@code POST /api/auth/login} and Swagger are public; everything else needs a token, and every
 *       endpoint must also carry {@code @PreAuthorize} (checked by {@code PreAuthorizeCoverageTest}).</li>
 *   <li>Error responses written here go through {@code ApiErrorWriter}, so they keep the API error format and
 *       the CORS headers.</li>
 *   <li>{@code DispatcherType.ERROR} is permitted so the container error page ({@code ApiErrorController}) is
 *       never answered with 401.</li>
 * </ul>
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JwtService jwtService,
            UserAccountRepository userAccountRepository,
            ApiErrorWriter apiErrorWriter,
            CorsProperties corsProperties,
            Clock clock
    ) throws Exception {
        // Created with `new`, not as beans: Boot registers every Filter bean as a container-level filter too,
        // so a bean would run once outside the security chain and once inside it.
        JwtAuthenticationFilter jwtFilter = new JwtAuthenticationFilter(
                jwtService,
                userAccountRepository,
                apiErrorWriter,
                clock
        );
        MustChangePasswordFilter mustChangePasswordFilter = new MustChangePasswordFilter(apiErrorWriter);

        return http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(corsConfigurationSource(corsProperties)))
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // Container error dispatches carry no authentication; never turn a 5xx into a 401.
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/login").permitAll()
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        .anyRequest().authenticated()
                )
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((req, res, e) ->
                                apiErrorWriter.write(res, HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Bạn cần đăng nhập"))
                        .accessDeniedHandler((req, res, e) ->
                                apiErrorWriter.write(res, HttpStatus.FORBIDDEN, "FORBIDDEN", "Bạn không có quyền thực hiện thao tác này"))
                )
                // This position is after CorsFilter, so 401/403 written by the filters keep the CORS headers.
                .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class)
                // Must come after the line above: HttpSecurity only knows the JWT filter's position once it is added.
                .addFilterAfter(mustChangePasswordFilter, JwtAuthenticationFilter.class)
                .build();
    }

    /** Requests rejected by the Spring Security firewall (e.g. {@code //} or {@code ;} in the path): 400 in the API format. */
    @Bean
    public RequestRejectedHandler requestRejectedHandler(ApiErrorWriter apiErrorWriter) {
        return (request, response, requestRejectedException) ->
                apiErrorWriter.write(response, HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Dữ liệu không hợp lệ");
    }

    /**
     * CORS for the frontend origins. Bearer tokens, not cookies, so credentials are off. {@code Content-Disposition}
     * is exposed so the frontend can read the file name of Excel exports.
     * A request from an origin that is not allowed is rejected by {@code CorsFilter} with a plain-text 403; the
     * browser hides that response from the page anyway, so it is not converted to the JSON error format.
     */
    private CorsConfigurationSource corsConfigurationSource(CorsProperties corsProperties) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(corsProperties.allowedOrigins());
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setExposedHeaders(List.of("Content-Disposition"));
        config.setAllowCredentials(false);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
