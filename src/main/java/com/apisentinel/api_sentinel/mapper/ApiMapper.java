package com.apisentinel.api_sentinel.mapper;

import com.apisentinel.api_sentinel.dto.*;
import com.apisentinel.api_sentinel.entity.*;

public final class ApiMapper {

    private ApiMapper() {
    }

    public static UserResponse toUserResponse(User user) {
        return new UserResponse(user.getId(), user.getEmail(), user.isEnabled(), user.getRoles());
    }

    public static MonitoredApiResponse toApiResponse(MonitoredApi api) {
        return new MonitoredApiResponse(
                api.getId(),
                api.getOwner().getId(),
                api.getName(),
                api.getUrl(),
                api.getHttpMethod(),
                api.getIntervalSeconds(),
                api.getTimeoutMs(),
                api.isEnabled(),
                api.getExpectedStatusCodes(),
                api.getExpectedBodySubstring(),
                api.getNextCheckAt(),
                api.getLastCheckedAt(),
                api.getLastStatus(),
                api.getLastLatencyMs(),
                api.getLastHttpStatus(),
                api.getCreatedAt(),
                api.getUpdatedAt()
        );
    }

    public static HealthCheckResponse toHealthCheckResponse(HealthCheck check) {
        return new HealthCheckResponse(
                check.getId(),
                check.getApi().getId(),
                check.getCheckedAt(),
                check.getStatus(),
                check.getResponseTimeMs(),
                check.getHttpStatusCode(),
                check.getErrorCategory(),
                check.getSanitizedErrorMessage()
        );
    }

    public static IncidentResponse toIncidentResponse(Incident incident) {
        return new IncidentResponse(
                incident.getId(),
                incident.getApi().getId(),
                incident.getApi().getName(),
                incident.getTitle(),
                incident.getFailureDetails(),
                incident.getStatus(),
                incident.getStartedAt(),
                incident.getLastFailureAt(),
                incident.getResolvedAt(),
                incident.getFailureCount()
        );
    }

    public static AuditEventResponse toAuditEventResponse(AuditEvent event) {
        return new AuditEventResponse(
                event.getId(),
                event.getActorId(),
                event.getActorEmail(),
                event.getAction(),
                event.getResourceType(),
                event.getResourceId(),
                event.getSafeMetadata(),
                event.getOccurredAt()
        );
    }
}
