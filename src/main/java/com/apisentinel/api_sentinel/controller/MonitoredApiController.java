package com.apisentinel.api_sentinel.controller;

import com.apisentinel.api_sentinel.dto.*;
import com.apisentinel.api_sentinel.exception.RateLimitExceededException;
import com.apisentinel.api_sentinel.security.RateLimiterService;
import com.apisentinel.api_sentinel.security.SentinelUserDetails;
import com.apisentinel.api_sentinel.service.MonitoredApiService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/apis")
public class MonitoredApiController {

    private final MonitoredApiService monitoredApiService;
    private final RateLimiterService rateLimiterService;

    public MonitoredApiController(MonitoredApiService monitoredApiService,
                                  RateLimiterService rateLimiterService) {
        this.monitoredApiService = monitoredApiService;
        this.rateLimiterService = rateLimiterService;
    }

    @GetMapping
    public PageResponse<MonitoredApiResponse> list(
            @AuthenticationPrincipal SentinelUserDetails actor,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir) {
        return monitoredApiService.list(actor, page, size, sortBy, sortDir);
    }

    @GetMapping("/{id}")
    public MonitoredApiResponse get(
            @AuthenticationPrincipal SentinelUserDetails actor,
            @PathVariable Long id) {
        return monitoredApiService.get(actor, id);
    }

    @PostMapping
    public ResponseEntity<MonitoredApiResponse> create(
            @AuthenticationPrincipal SentinelUserDetails actor,
            @Valid @RequestBody MonitoredApiRequest request) {
        checkWriteRateLimit(actor);
        MonitoredApiResponse created = monitoredApiService.create(actor, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}")
    public MonitoredApiResponse update(
            @AuthenticationPrincipal SentinelUserDetails actor,
            @PathVariable Long id,
            @Valid @RequestBody MonitoredApiRequest request) {
        checkWriteRateLimit(actor);
        return monitoredApiService.update(actor, id, request);
    }

    @PatchMapping("/{id}/enabled")
    public MonitoredApiResponse toggleEnabled(
            @AuthenticationPrincipal SentinelUserDetails actor,
            @PathVariable Long id,
            @Valid @RequestBody ToggleEnabledRequest request) {
        checkWriteRateLimit(actor);
        return monitoredApiService.setEnabled(actor, id, request.enabled());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> archive(
            @AuthenticationPrincipal SentinelUserDetails actor,
            @PathVariable Long id) {
        checkWriteRateLimit(actor);
        monitoredApiService.archive(actor, id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/checks")
    public PageResponse<HealthCheckResponse> checks(
            @AuthenticationPrincipal SentinelUserDetails actor,
            @PathVariable Long id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        return monitoredApiService.listChecks(actor, id, page, size);
    }

    private void checkWriteRateLimit(SentinelUserDetails actor) {
        if (!rateLimiterService.allowApiRequest("user:" + actor.getId())) {
            throw new RateLimitExceededException("Rate limit exceeded; please slow down");
        }
    }
}
