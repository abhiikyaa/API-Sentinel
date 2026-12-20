package com.apisentinel.api_sentinel.dto;

import com.apisentinel.api_sentinel.entity.ApiStatus;
import java.time.Instant;

public record MonitoredApiResponse(
        Long id,
        Long ownerId,
        String name,
        String url,
        String httpMethod,
        int intervalSeconds,
        int timeoutMs,
        boolean enabled,
        String expectedStatusCodes,
        String expectedBodySubstring,
        Instant nextCheckAt,
        Instant lastCheckedAt,
        ApiStatus lastStatus,
        Long lastLatencyMs,
        Integer lastHttpStatus,
        Instant createdAt,
        Instant updatedAt
) {
}
