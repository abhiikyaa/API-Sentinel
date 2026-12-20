package com.apisentinel.api_sentinel.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.Set;

@ConfigurationProperties(prefix = "sentinel.monitoring")
public record MonitoringProperties(
        boolean schedulerEnabled,
        Duration pollInterval,
        int maxConcurrentChecks,
        int maxResponseBytes,
        Duration connectTimeout,
        Duration requestTimeout,
        int minIntervalSeconds,
        int maxIntervalSeconds,
        int minTimeoutMs,
        int maxTimeoutMs,
        boolean allowRedirects,
        int maxRedirects,
        boolean allowArbitraryPublicHosts,
        Set<Integer> allowedPorts,
        Set<String> allowedHosts,
        int perTargetMinSpacingSeconds
) {
    public MonitoringProperties {
        if (pollInterval == null || pollInterval.isNegative() || pollInterval.isZero()) {
            pollInterval = Duration.ofSeconds(15);
        }
        if (maxConcurrentChecks <= 0) {
            throw new IllegalArgumentException("maxConcurrentChecks must be positive");
        }
        if (maxResponseBytes <= 0) {
            throw new IllegalArgumentException("maxResponseBytes must be positive");
        }
        if (connectTimeout == null || connectTimeout.isNegative() || connectTimeout.isZero()) {
            connectTimeout = Duration.ofSeconds(3);
        }
        if (requestTimeout == null || requestTimeout.isNegative() || requestTimeout.isZero()) {
            requestTimeout = Duration.ofSeconds(10);
        }
        if (minIntervalSeconds < 5 || maxIntervalSeconds < minIntervalSeconds) {
            throw new IllegalArgumentException("Invalid monitoring interval bounds");
        }
        if (minTimeoutMs < 100 || maxTimeoutMs < minTimeoutMs) {
            throw new IllegalArgumentException("Invalid monitoring timeout bounds");
        }
        if (maxRedirects < 0 || maxRedirects > 5) {
            throw new IllegalArgumentException("maxRedirects must be between 0 and 5");
        }
        allowedPorts = allowedPorts == null || allowedPorts.isEmpty() ? Set.of(80, 443) : Set.copyOf(allowedPorts);
        allowedHosts = allowedHosts == null ? Set.of() : allowedHosts.stream()
                .filter(h -> h != null && !h.isBlank())
                .map(h -> h.trim().toLowerCase(java.util.Locale.ROOT))
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
    }
}
