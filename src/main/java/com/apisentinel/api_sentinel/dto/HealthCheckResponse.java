package com.apisentinel.api_sentinel.dto;

import com.apisentinel.api_sentinel.entity.CheckStatus;
import java.time.Instant;

public record HealthCheckResponse(
        Long id,
        Long apiId,
        Instant checkedAt,
        CheckStatus status,
        long responseTimeMs,
        Integer httpStatusCode,
        String errorCategory,
        String sanitizedErrorMessage
) {
}
