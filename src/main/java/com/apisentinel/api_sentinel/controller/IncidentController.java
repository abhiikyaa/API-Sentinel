package com.apisentinel.api_sentinel.controller;

import com.apisentinel.api_sentinel.dto.IncidentResponse;
import com.apisentinel.api_sentinel.dto.PageResponse;
import com.apisentinel.api_sentinel.entity.IncidentStatus;
import com.apisentinel.api_sentinel.security.SentinelUserDetails;
import com.apisentinel.api_sentinel.service.IncidentQueryService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/incidents")
public class IncidentController {

    private final IncidentQueryService incidentQueryService;

    public IncidentController(IncidentQueryService incidentQueryService) {
        this.incidentQueryService = incidentQueryService;
    }

    @GetMapping
    public PageResponse<IncidentResponse> list(
            @AuthenticationPrincipal SentinelUserDetails actor,
            @RequestParam(required = false) IncidentStatus status,
            @RequestParam(required = false) Long apiId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return incidentQueryService.list(actor, status, apiId, page, size);
    }

    @GetMapping("/{id}")
    public IncidentResponse get(
            @AuthenticationPrincipal SentinelUserDetails actor,
            @PathVariable Long id) {
        return incidentQueryService.get(actor, id);
    }
}
