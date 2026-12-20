package com.apisentinel.api_sentinel.monitoring;

import com.apisentinel.api_sentinel.entity.CheckStatus;

import java.time.Instant;

public record HealthCheckOutcome(
        Instant checkedAt,
        CheckStatus status,
        long responseTimeMs,
        Integer httpStatusCode,
        String errorCategory,
        String sanitizedErrorMessage
) {
    public static HealthCheckOutcome healthy(Instant checkedAt, long responseTimeMs, int statusCode) {
        return new HealthCheckOutcome(checkedAt, CheckStatus.HEALTHY, responseTimeMs, statusCode, null, null);
    }

    public static HealthCheckOutcome unhealthy(Instant checkedAt, long responseTimeMs,
                                                 Integer statusCode, String errorCategory, String message) {
        return new HealthCheckOutcome(checkedAt, CheckStatus.UNHEALTHY, responseTimeMs, statusCode, errorCategory, message);
    }
}
