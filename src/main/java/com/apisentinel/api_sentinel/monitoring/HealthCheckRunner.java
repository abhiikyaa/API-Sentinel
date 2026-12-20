package com.apisentinel.api_sentinel.monitoring;

import com.apisentinel.api_sentinel.entity.MonitoredApi;
import com.apisentinel.api_sentinel.incident.IncidentService;
import com.apisentinel.api_sentinel.repository.MonitoredApiRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
public class HealthCheckRunner {

    private final MonitoredApiRepository apiRepository;
    private final SafeHttpMonitoringClient monitoringClient;
    private final IncidentService incidentService;

    public HealthCheckRunner(MonitoredApiRepository apiRepository,
                             SafeHttpMonitoringClient monitoringClient,
                             IncidentService incidentService) {
        this.apiRepository = apiRepository;
        this.monitoringClient = monitoringClient;
        this.incidentService = incidentService;
    }

    /**
     * Reads endpoint configuration in a short transaction, performs outbound HTTP I/O
     * WITHOUT holding a DB connection, then persists result + incident state transactionally.
     */
    public void executeAndRecord(Long apiId) {
        Optional<CheckSpec> specOpt = loadSpec(apiId);
        if (specOpt.isEmpty()) {
            return;
        }
        CheckSpec spec = specOpt.get();
        HealthCheckOutcome outcome = monitoringClient.execute(
                spec.url(),
                spec.httpMethod(),
                spec.timeoutMs(),
                spec.expectedStatusCodes(),
                spec.expectedBodySubstring()
        );
        incidentService.persistCheckAndTransition(apiId, outcome);
    }

    @Transactional(readOnly = true)
    Optional<CheckSpec> loadSpec(Long apiId) {
        return apiRepository.findActiveById(apiId)
                .filter(MonitoredApi::isEnabled)
                .map(api -> new CheckSpec(
                        api.getUrl(),
                        api.getHttpMethod(),
                        api.getTimeoutMs(),
                        api.getExpectedStatusCodes(),
                        api.getExpectedBodySubstring()
                ));
    }

    record CheckSpec(
            String url,
            String httpMethod,
            int timeoutMs,
            String expectedStatusCodes,
            String expectedBodySubstring
    ) {
    }
}
