package com.apisentinel.api_sentinel.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "health_checks")
public class HealthCheck {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "api_id", nullable = false)
    private MonitoredApi api;

    @Column(name = "checked_at", nullable = false)
    private Instant checkedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CheckStatus status;

    @Column(name = "response_time_ms", nullable = false)
    private long responseTimeMs;

    @Column(name = "http_status_code")
    private Integer httpStatusCode;

    @Column(name = "error_category", length = 48)
    private String errorCategory;

    @Column(name = "sanitized_error_message", length = 500)
    private String sanitizedErrorMessage;

    protected HealthCheck() {
    }

    public HealthCheck(MonitoredApi api, Instant checkedAt, CheckStatus status, long responseTimeMs,
                       Integer httpStatusCode, String errorCategory, String sanitizedErrorMessage) {
        this.api = api;
        this.checkedAt = checkedAt;
        this.status = status;
        this.responseTimeMs = responseTimeMs;
        this.httpStatusCode = httpStatusCode;
        this.errorCategory = errorCategory;
        this.sanitizedErrorMessage = sanitizedErrorMessage;
    }

    public Long getId() { return id; }
    public MonitoredApi getApi() { return api; }
    public Instant getCheckedAt() { return checkedAt; }
    public CheckStatus getStatus() { return status; }
    public long getResponseTimeMs() { return responseTimeMs; }
    public Integer getHttpStatusCode() { return httpStatusCode; }
    public String getErrorCategory() { return errorCategory; }
    public String getSanitizedErrorMessage() { return sanitizedErrorMessage; }
}
