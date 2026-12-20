package com.apisentinel.api_sentinel.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.List;

@ConfigurationProperties(prefix = "sentinel.security")
public record SecurityProperties(
        List<String> corsAllowedOrigins,
        int loginMaxAttempts,
        Duration loginWindow,
        int apiMaxRequestsPerMinute,
        int bcryptStrength,
        boolean seedDevAdmin
) {
    public SecurityProperties {
        corsAllowedOrigins = corsAllowedOrigins == null ? List.of() : corsAllowedOrigins.stream()
                .filter(o -> o != null && !o.isBlank())
                .map(String::trim)
                .toList();
        if (loginMaxAttempts <= 0) {
            loginMaxAttempts = 5;
        }
        if (loginWindow == null || loginWindow.isNegative() || loginWindow.isZero()) {
            loginWindow = Duration.ofMinutes(1);
        }
        if (apiMaxRequestsPerMinute <= 0) {
            apiMaxRequestsPerMinute = 60;
        }
        if (bcryptStrength < 4 || bcryptStrength > 16) {
            throw new IllegalArgumentException("bcryptStrength must be between 4 and 16");
        }
    }
}
