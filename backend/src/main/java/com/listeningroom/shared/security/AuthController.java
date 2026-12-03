package com.listeningroom.shared.security;

import com.listeningroom.shared.config.AppProperties;
import com.listeningroom.shared.dto.ApiResponse;
import com.listeningroom.shared.exception.ForbiddenException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.sql.DataSource;
import java.sql.Connection;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class AuthController {

    private final JwtService jwtService;
    private final AppProperties appProperties;
    private final DataSource dataSource;

    public AuthController(JwtService jwtService, AppProperties appProperties, DataSource dataSource) {
        this.jwtService = jwtService;
        this.appProperties = appProperties;
        this.dataSource = dataSource;
    }

    @PostMapping("/auth/session")
    public ApiResponse<SessionResponse> createSession(@Valid @RequestBody SessionRequest request) {
        boolean isAdmin = false;
        if (request.adminKey() != null && !request.adminKey().isBlank()) {
            String configuredKey = appProperties.getAdmin().getBootstrapKey();
            if (configuredKey == null || configuredKey.isBlank() || !configuredKey.equals(request.adminKey().trim())) {
                throw new ForbiddenException("INVALID_ADMIN_KEY", "Invalid admin bootstrap key");
            }
            isAdmin = true;
        }

        UUID userId = request.userId() != null ? request.userId() : UUID.randomUUID();
        AuthenticatedUser user = new AuthenticatedUser(userId, request.displayName().trim(), isAdmin);
        String token = jwtService.generateToken(user);

        return ApiResponse.ok(
                "Session created",
                new SessionResponse(token, user.userId(), user.displayName(), isAdmin ? "ADMIN" : "USER")
        );
    }

    @GetMapping("/auth/me")
    public ApiResponse<SessionResponse> currentSession() {
        AuthenticatedUser user = SecurityUtils.currentUser();
        return ApiResponse.ok(
                new SessionResponse(null, user.userId(), user.displayName(), user.admin() ? "ADMIN" : "USER")
        );
    }

    @GetMapping("/health")
    public ResponseEntity<ApiResponse<Map<String, Object>>> health() {
        try (Connection connection = dataSource.getConnection()) {
            boolean valid = connection.isValid(2);
            String product = connection.getMetaData().getDatabaseProductName();
            if (!valid) {
                return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                        .body(ApiResponse.ok("Database unhealthy", Map.of("status", "DOWN", "database", product)));
            }
            return ResponseEntity.ok(
                    ApiResponse.ok("Service healthy", Map.of("status", "UP", "database", product))
            );
        } catch (Exception ex) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(ApiResponse.ok("Database connection failed", Map.of("status", "DOWN")));
        }
    }

    public record SessionRequest(
            UUID userId,
            @NotBlank(message = "Display name is required")
            @Size(min = 2, max = 50, message = "Display name must be between 2 and 50 characters")
            String displayName,
            String adminKey
    ) {
    }

    public record SessionResponse(
            String token,
            UUID userId,
            String displayName,
            String globalRole
    ) {
    }
}
