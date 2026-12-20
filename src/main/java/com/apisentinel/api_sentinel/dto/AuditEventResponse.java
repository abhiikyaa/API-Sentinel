package com.apisentinel.api_sentinel.dto;

import java.time.Instant;

public record AuditEventResponse(
        Long id,
        Long actorId,
        String actorEmail,
        String action,
        String resourceType,
        Long resourceId,
        String safeMetadata,
        Instant occurredAt
) {
}
