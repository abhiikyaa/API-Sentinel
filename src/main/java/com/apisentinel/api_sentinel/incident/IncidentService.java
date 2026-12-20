package com.apisentinel.api_sentinel.incident;

import com.apisentinel.api_sentinel.entity.*;
import com.apisentinel.api_sentinel.monitoring.HealthCheckOutcome;
import com.apisentinel.api_sentinel.repository.HealthCheckRepository;
import com.apisentinel.api_sentinel.repository.IncidentRepository;
import com.apisentinel.api_sentinel.repository.MonitoredApiRepository;
import com.apisentinel.api_sentinel.security.AuditService;
import com.apisentinel.api_sentinel.security.LogSanitizer;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
public class IncidentService {

    private final MonitoredApiRepository apiRepository;
    private final HealthCheckRepository healthCheckRepository;
    private final IncidentRepository incidentRepository;
    private final AuditService auditService;

    public IncidentService(MonitoredApiRepository apiRepository,
                           HealthCheckRepository healthCheckRepository,
                           IncidentRepository incidentRepository,
                           AuditService auditService) {
        this.apiRepository = apiRepository;
        this.healthCheckRepository = healthCheckRepository;
        this.incidentRepository = incidentRepository;
        this.auditService = auditService;
    }

    /**
     * Single transactional boundary that locks the endpoint row, persists the HealthCheck,
     * updates endpoint summary state, and performs concurrency-safe Incident transitions.
     * Reinforced at the database layer by uk_incidents_one_open (api_id, open_guard).
     */
    @Transactional
    public void persistCheckAndTransition(Long apiId, HealthCheckOutcome outcome) {
        Optional<MonitoredApi> lockedOpt = apiRepository.findActiveByIdForUpdate(apiId);
        if (lockedOpt.isEmpty()) {
            return; // Endpoint was archived while check was in flight
        }
        MonitoredApi api = lockedOpt.get();
        if (!api.isEnabled()) {
            return; // Endpoint was disabled while check was in flight
        }

        HealthCheck check = new HealthCheck(
                api,
                outcome.checkedAt(),
                outcome.status(),
                outcome.responseTimeMs(),
                outcome.httpStatusCode(),
                outcome.errorCategory(),
                outcome.sanitizedErrorMessage() != null ? LogSanitizer.sanitize(outcome.sanitizedErrorMessage(), 500) : null
        );
        healthCheckRepository.save(check);

        api.recordCheckResult(outcome.checkedAt(), outcome.status(), outcome.responseTimeMs(), outcome.httpStatusCode());

        Optional<Incident> openIncidentOpt = incidentRepository.findOpenByApiIdForUpdate(apiId);

        if (outcome.status() == CheckStatus.UNHEALTHY) {
            String detail = buildFailureDetail(outcome);
            if (openIncidentOpt.isPresent()) {
                openIncidentOpt.get().recordRepeatedFailure(outcome.checkedAt(), detail);
            } else {
                String title = api.getName() + " health check failure";
                Incident incident = incidentRepository.save(Incident.openNew(api, title, detail, outcome.checkedAt()));
                auditService.record(null, "INCIDENT_OPENED", "INCIDENT", incident.getId(),
                        "apiId=" + apiId + ",category=" + outcome.errorCategory());
            }
        } else {
            if (openIncidentOpt.isPresent()) {
                Incident incident = openIncidentOpt.get();
                incident.resolve(outcome.checkedAt());
                auditService.record(null, "INCIDENT_RESOLVED", "INCIDENT", incident.getId(),
                        "apiId=" + apiId + ",httpStatus=" + outcome.httpStatusCode());
            }
        }
    }

    private String buildFailureDetail(HealthCheckOutcome outcome) {
        String category = outcome.errorCategory() != null ? outcome.errorCategory() : "UNKNOWN_FAILURE";
        String msg = outcome.sanitizedErrorMessage() != null ? outcome.sanitizedErrorMessage() : "";
        return LogSanitizer.sanitize(category + (msg.isEmpty() ? "" : ": " + msg), 500);
    }
}
