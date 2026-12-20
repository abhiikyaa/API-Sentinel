package com.apisentinel.api_sentinel.dto;

public record DashboardSummaryResponse(
        long totalEndpoints,
        long healthyEndpoints,
        long unhealthyEndpoints,
        long unknownEndpoints,
        long disabledEndpoints,
        long openIncidents,
        long resolvedIncidents
) {
}
