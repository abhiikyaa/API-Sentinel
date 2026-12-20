package com.apisentinel.api_sentinel.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "incidents")
public class Incident {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "api_id", nullable = false)
    private MonitoredApi api;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(name = "failure_details", length = 500)
    private String failureDetails;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private IncidentStatus status;

    @Column(name = "open_guard")
    private Byte openGuard;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "last_failure_at", nullable = false)
    private Instant lastFailureAt;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    @Column(name = "failure_count", nullable = false)
    private int failureCount = 1;

    protected Incident() {
    }

    public static Incident openNew(MonitoredApi api, String title, String failureDetails, Instant startedAt) {
        Incident incident = new Incident();
        incident.api = api;
        incident.title = truncate(title, 200);
        incident.failureDetails = truncate(failureDetails, 500);
        incident.status = IncidentStatus.OPEN;
        incident.openGuard = 1;
        incident.startedAt = startedAt;
        incident.lastFailureAt = startedAt;
        incident.failureCount = 1;
        return incident;
    }

    public void recordRepeatedFailure(Instant failedAt, String failureDetails) {
        this.lastFailureAt = failedAt;
        if (failureDetails != null && !failureDetails.isBlank()) {
            this.failureDetails = truncate(failureDetails, 500);
        }
        this.failureCount += 1;
    }

    public void resolve(Instant resolvedAt) {
        this.status = IncidentStatus.RESOLVED;
        this.openGuard = null;
        this.resolvedAt = resolvedAt;
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }

    public Long getId() { return id; }
    public MonitoredApi getApi() { return api; }
    public String getTitle() { return title; }
    public String getFailureDetails() { return failureDetails; }
    public IncidentStatus getStatus() { return status; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getLastFailureAt() { return lastFailureAt; }
    public Instant getResolvedAt() { return resolvedAt; }
    public int getFailureCount() { return failureCount; }
}
