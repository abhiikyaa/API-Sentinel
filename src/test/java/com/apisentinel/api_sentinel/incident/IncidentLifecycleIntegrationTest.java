package com.apisentinel.api_sentinel.incident;

import com.apisentinel.api_sentinel.entity.*;
import com.apisentinel.api_sentinel.monitoring.HealthCheckOutcome;
import com.apisentinel.api_sentinel.repository.HealthCheckRepository;
import com.apisentinel.api_sentinel.repository.IncidentRepository;
import com.apisentinel.api_sentinel.repository.MonitoredApiRepository;
import com.apisentinel.api_sentinel.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.util.EnumSet;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
class IncidentLifecycleIntegrationTest {

    @Autowired private IncidentService incidentService;
    @Autowired private UserRepository userRepository;
    @Autowired private MonitoredApiRepository apiRepository;
    @Autowired private HealthCheckRepository healthCheckRepository;
    @Autowired private IncidentRepository incidentRepository;

    private MonitoredApi testApi;

    @BeforeEach
    void setUp() {
        User owner = userRepository.save(new User(
                "incident-" + UUID.randomUUID() + "@example.com",
                "$2a$04$dummyhashdummyhashdummyhashdummyhashdummyhashdummy",
                EnumSet.of(RoleName.USER)
        ));
        testApi = apiRepository.save(new MonitoredApi(
                owner, "Payments API", "https://api.example.com/health",
                "GET", 60, 3000, "200-299", null, true, Instant.now()
        ));
    }

    @Test
    void failureRepeatedFailureRecoveryAndNewFailureLifecycle() {
        Instant t1 = Instant.now().minusSeconds(300);
        Instant t2 = t1.plusSeconds(60);
        Instant t3 = t2.plusSeconds(60);
        Instant t4 = t3.plusSeconds(60);

        // 1. First failure -> opens incident
        incidentService.persistCheckAndTransition(testApi.getId(),
                HealthCheckOutcome.unhealthy(t1, 150, 503, "UNEXPECTED_STATUS", "HTTP 503"));
        var incidents = incidentRepository.searchAll(null, testApi.getId(), PageRequest.of(0, 10)).getContent();
        assertThat(incidents).hasSize(1);
        assertThat(incidents.get(0).getStatus()).isEqualTo(IncidentStatus.OPEN);
        assertThat(incidents.get(0).getFailureCount()).isEqualTo(1);

        // 2. Repeated failure -> updates same incident, no duplicate
        incidentService.persistCheckAndTransition(testApi.getId(),
                HealthCheckOutcome.unhealthy(t2, 200, null, "TIMEOUT", "Timed out"));
        incidents = incidentRepository.searchAll(null, testApi.getId(), PageRequest.of(0, 10)).getContent();
        assertThat(incidents).hasSize(1);
        assertThat(incidents.get(0).getFailureCount()).isEqualTo(2);
        assertThat(incidents.get(0).getLastFailureAt()).isEqualTo(t2);

        // 3. Recovery -> resolves incident
        incidentService.persistCheckAndTransition(testApi.getId(),
                HealthCheckOutcome.healthy(t3, 42, 200));
        incidents = incidentRepository.searchAll(null, testApi.getId(), PageRequest.of(0, 10)).getContent();
        assertThat(incidents).hasSize(1);
        assertThat(incidents.get(0).getStatus()).isEqualTo(IncidentStatus.RESOLVED);
        assertThat(incidents.get(0).getResolvedAt()).isEqualTo(t3);

        // 4. Subsequent new failure -> creates a NEW incident
        incidentService.persistCheckAndTransition(testApi.getId(),
                HealthCheckOutcome.unhealthy(t4, 300, 502, "UNEXPECTED_STATUS", "HTTP 502"));
        incidents = incidentRepository.searchAll(null, testApi.getId(), PageRequest.of(0, 10)).getContent();
        assertThat(incidents).hasSize(2);
        assertThat(incidents.stream().filter(i -> i.getStatus() == IncidentStatus.OPEN).count()).isEqualTo(1);
        assertThat(incidents.stream().filter(i -> i.getStatus() == IncidentStatus.RESOLVED).count()).isEqualTo(1);

        // History rows persisted for all 4 checks
        assertThat(healthCheckRepository.findByApiIdOrderByCheckedAtDesc(testApi.getId(), PageRequest.of(0, 10))
                .getTotalElements()).isEqualTo(4);
    }

    @Test
    void databaseConstraintRejectsDuplicateOpenIncidents() {
        Instant now = Instant.now();
        incidentRepository.saveAndFlush(Incident.openNew(testApi, "First open", "503", now));

        assertThatThrownBy(() -> incidentRepository.saveAndFlush(
                Incident.openNew(testApi, "Duplicate open", "503", now.plusSeconds(10))
        )).isInstanceOf(DataIntegrityViolationException.class);
    }
}
