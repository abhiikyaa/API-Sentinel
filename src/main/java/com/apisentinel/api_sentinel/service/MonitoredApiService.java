package com.apisentinel.api_sentinel.service;

import com.apisentinel.api_sentinel.config.MonitoringProperties;
import com.apisentinel.api_sentinel.dto.*;
import com.apisentinel.api_sentinel.entity.MonitoredApi;
import com.apisentinel.api_sentinel.entity.User;
import com.apisentinel.api_sentinel.exception.BadRequestException;
import com.apisentinel.api_sentinel.exception.ResourceNotFoundException;
import com.apisentinel.api_sentinel.mapper.ApiMapper;
import com.apisentinel.api_sentinel.monitoring.ExpectedStatusPolicy;
import com.apisentinel.api_sentinel.monitoring.UrlSafetyValidator;
import com.apisentinel.api_sentinel.repository.HealthCheckRepository;
import com.apisentinel.api_sentinel.repository.MonitoredApiRepository;
import com.apisentinel.api_sentinel.repository.UserRepository;
import com.apisentinel.api_sentinel.security.AuditService;
import com.apisentinel.api_sentinel.security.SentinelUserDetails;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Set;

@Service
public class MonitoredApiService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of("id", "name", "lastCheckedAt", "lastStatus", "lastLatencyMs", "createdAt");

    private final MonitoredApiRepository apiRepository;
    private final HealthCheckRepository healthCheckRepository;
    private final UserRepository userRepository;
    private final UrlSafetyValidator urlSafetyValidator;
    private final MonitoringProperties monitoringProperties;
    private final AuditService auditService;

    public MonitoredApiService(MonitoredApiRepository apiRepository,
                               HealthCheckRepository healthCheckRepository,
                               UserRepository userRepository,
                               UrlSafetyValidator urlSafetyValidator,
                               MonitoringProperties monitoringProperties,
                               AuditService auditService) {
        this.apiRepository = apiRepository;
        this.healthCheckRepository = healthCheckRepository;
        this.userRepository = userRepository;
        this.urlSafetyValidator = urlSafetyValidator;
        this.monitoringProperties = monitoringProperties;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<MonitoredApiResponse> list(SentinelUserDetails actor, int page, int size, String sortBy, String sortDir) {
        Pageable pageable = buildPageable(page, size, sortBy, sortDir);
        Page<MonitoredApi> result = actor.isAdmin()
                ? apiRepository.findAllActive(pageable)
                : apiRepository.findAllActiveByOwnerId(actor.getId(), pageable);
        return PageResponse.from(result.map(ApiMapper::toApiResponse));
    }

    @Transactional(readOnly = true)
    public MonitoredApiResponse get(SentinelUserDetails actor, Long id) {
        MonitoredApi api = findAuthorized(actor, id);
        return ApiMapper.toApiResponse(api);
    }

    @Transactional
    public MonitoredApiResponse create(SentinelUserDetails actor, MonitoredApiRequest req) {
        validateRequest(req);
        User owner = userRepository.findById(actor.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        String statusCodes = normalizeStatusCodes(req.expectedStatusCodes());
        String bodyCheck = normalizeOptional(req.expectedBodySubstring());
        boolean enabled = req.enabled() == null || req.enabled();

        MonitoredApi api = new MonitoredApi(
                owner,
                req.name().trim(),
                req.url().trim(),
                req.httpMethod(),
                req.intervalSeconds(),
                req.timeoutMs(),
                statusCodes,
                bodyCheck,
                enabled,
                Instant.now()
        );
        MonitoredApi saved = apiRepository.save(api);
        auditService.record(actor, "ENDPOINT_CREATED", "MONITORED_API", saved.getId(),
                "method=" + saved.getHttpMethod() + ",intervalSeconds=" + saved.getIntervalSeconds());
        return ApiMapper.toApiResponse(saved);
    }

    @Transactional
    public MonitoredApiResponse update(SentinelUserDetails actor, Long id, MonitoredApiRequest req) {
        validateRequest(req);
        MonitoredApi api = findAuthorized(actor, id);

        api.setName(req.name().trim());
        api.setUrl(req.url().trim());
        api.setHttpMethod(req.httpMethod());
        api.setIntervalSeconds(req.intervalSeconds());
        api.setTimeoutMs(req.timeoutMs());
        api.setExpectedStatusCodes(normalizeStatusCodes(req.expectedStatusCodes()));
        api.setExpectedBodySubstring(normalizeOptional(req.expectedBodySubstring()));
        if (req.enabled() != null) {
            api.setEnabled(req.enabled());
        }
        api.setNextCheckAt(Instant.now());

        auditService.record(actor, "ENDPOINT_UPDATED", "MONITORED_API", api.getId(),
                "enabled=" + api.isEnabled() + ",intervalSeconds=" + api.getIntervalSeconds());
        return ApiMapper.toApiResponse(api);
    }

    @Transactional
    public MonitoredApiResponse setEnabled(SentinelUserDetails actor, Long id, boolean enabled) {
        MonitoredApi api = findAuthorized(actor, id);
        api.setEnabled(enabled);
        if (enabled) {
            api.setNextCheckAt(Instant.now());
        }
        auditService.record(actor, enabled ? "ENDPOINT_ENABLED" : "ENDPOINT_DISABLED",
                "MONITORED_API", api.getId(), null);
        return ApiMapper.toApiResponse(api);
    }

    @Transactional
    public void archive(SentinelUserDetails actor, Long id) {
        MonitoredApi api = findAuthorized(actor, id);
        api.archive();
        auditService.record(actor, "ENDPOINT_ARCHIVED", "MONITORED_API", api.getId(), null);
    }

    @Transactional(readOnly = true)
    public PageResponse<HealthCheckResponse> listChecks(SentinelUserDetails actor, Long id, int page, int size) {
        findAuthorized(actor, id);
        Pageable pageable = PageRequest.of(Math.max(0, page), clampSize(size));
        return PageResponse.from(healthCheckRepository.findByApiIdOrderByCheckedAtDesc(id, pageable)
                .map(ApiMapper::toHealthCheckResponse));
    }

    private MonitoredApi findAuthorized(SentinelUserDetails actor, Long id) {
        // Return 404 rather than leaking whether another user's resource ID exists (IDOR protection)
        return (actor.isAdmin()
                ? apiRepository.findActiveById(id)
                : apiRepository.findActiveByIdAndOwnerId(id, actor.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Endpoint not found"));
    }

    private void validateRequest(MonitoredApiRequest req) {
        if (req.intervalSeconds() < monitoringProperties.minIntervalSeconds()
                || req.intervalSeconds() > monitoringProperties.maxIntervalSeconds()) {
            throw new BadRequestException("intervalSeconds out of permitted bounds");
        }
        if (req.timeoutMs() < monitoringProperties.minTimeoutMs()
                || req.timeoutMs() > monitoringProperties.maxTimeoutMs()) {
            throw new BadRequestException("timeoutMs out of permitted bounds");
        }
        ExpectedStatusPolicy.parse(req.expectedStatusCodes());
        try {
            urlSafetyValidator.validate(req.url());
        } catch (UrlSafetyValidator.UnsafeUrlException ex) {
            throw new BadRequestException(ex.getMessage());
        }
    }

    private String normalizeStatusCodes(String raw) {
        return raw == null || raw.isBlank() ? "200-299" : raw.trim();
    }

    private String normalizeOptional(String raw) {
        return raw == null || raw.isBlank() ? null : raw.trim();
    }

    private Pageable buildPageable(int page, int size, String sortBy, String sortDir) {
        String field = sortBy != null && ALLOWED_SORT_FIELDS.contains(sortBy) ? sortBy : "createdAt";
        Sort.Direction direction = "asc".equalsIgnoreCase(sortDir) ? Sort.Direction.ASC : Sort.Direction.DESC;
        return PageRequest.of(Math.max(0, page), clampSize(size), Sort.by(direction, field));
    }

    private int clampSize(int size) {
        if (size <= 0) return 20;
        return Math.min(size, MAX_PAGE_SIZE);
    }
}
