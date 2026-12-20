package com.apisentinel.api_sentinel.dto;

import com.apisentinel.api_sentinel.entity.IncidentStatus;
import java.time.Instant;

public record IncidentResponse(
        Long id,
        Long apiId,
        String apiName,
        String title,
        String failureDetails,
        IncidentStatus status,
        Instant startedAt,
        Instant lastFailureAt,
        Instant resolvedAt,
        int failureCount
) {
}
