package com.apisentinel.api_sentinel.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "monitored_apis")
public class MonitoredApi {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false, length = 2048)
    private String url;

    @Column(name = "http_method", nullable = false, length = 10)
    private String httpMethod = "GET";

    @Column(name = "interval_seconds", nullable = false)
    private int intervalSeconds;

    @Column(name = "timeout_ms", nullable = false)
    private int timeoutMs;

    @Column(nullable = false)
    private boolean enabled = true;

    @Column(nullable = false)
    private boolean archived = false;

    @Column(name = "expected_status_codes", nullable = false, length = 100)
    private String expectedStatusCodes = "200-299";

    @Column(name = "expected_body_substring", length = 255)
    private String expectedBodySubstring;

    @Column(name = "next_check_at", nullable = false)
    private Instant nextCheckAt;

    @Column(name = "last_checked_at")
    private Instant lastCheckedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "last_status", nullable = false, length = 20)
    private ApiStatus lastStatus = ApiStatus.UNKNOWN;

    @Column(name = "last_latency_ms")
    private Long lastLatencyMs;

    @Column(name = "last_http_status")
    private Integer lastHttpStatus;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected MonitoredApi() {
    }

    public MonitoredApi(User owner, String name, String url, String httpMethod,
                        int intervalSeconds, int timeoutMs,
                        String expectedStatusCodes, String expectedBodySubstring,
                        boolean enabled, Instant nextCheckAt) {
        this.owner = owner;
        this.name = name;
        this.url = url;
        this.httpMethod = httpMethod;
        this.intervalSeconds = intervalSeconds;
        this.timeoutMs = timeoutMs;
        this.expectedStatusCodes = expectedStatusCodes;
        this.expectedBodySubstring = expectedBodySubstring;
        this.enabled = enabled;
        this.archived = false;
        this.nextCheckAt = nextCheckAt;
        this.lastStatus = ApiStatus.UNKNOWN;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
        if (this.nextCheckAt == null) {
            this.nextCheckAt = now;
        }
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public void recordCheckResult(Instant checkedAt, CheckStatus status, long latencyMs, Integer httpStatusCode) {
        this.lastCheckedAt = checkedAt;
        this.lastStatus = status == CheckStatus.HEALTHY ? ApiStatus.HEALTHY : ApiStatus.UNHEALTHY;
        this.lastLatencyMs = latencyMs;
        this.lastHttpStatus = httpStatusCode;
        this.nextCheckAt = checkedAt.plusSeconds(this.intervalSeconds);
    }

    public void archive() {
        this.archived = true;
        this.enabled = false;
    }

    public Long getId() { return id; }
    public User getOwner() { return owner; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getUrl() { return url; }
    public void setUrl(String url) { this.url = url; }
    public String getHttpMethod() { return httpMethod; }
    public void setHttpMethod(String httpMethod) { this.httpMethod = httpMethod; }
    public int getIntervalSeconds() { return intervalSeconds; }
    public void setIntervalSeconds(int intervalSeconds) { this.intervalSeconds = intervalSeconds; }
    public int getTimeoutMs() { return timeoutMs; }
    public void setTimeoutMs(int timeoutMs) { this.timeoutMs = timeoutMs; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public boolean isArchived() { return archived; }
    public String getExpectedStatusCodes() { return expectedStatusCodes; }
    public void setExpectedStatusCodes(String expectedStatusCodes) { this.expectedStatusCodes = expectedStatusCodes; }
    public String getExpectedBodySubstring() { return expectedBodySubstring; }
    public void setExpectedBodySubstring(String expectedBodySubstring) { this.expectedBodySubstring = expectedBodySubstring; }
    public Instant getNextCheckAt() { return nextCheckAt; }
    public void setNextCheckAt(Instant nextCheckAt) { this.nextCheckAt = nextCheckAt; }
    public Instant getLastCheckedAt() { return lastCheckedAt; }
    public ApiStatus getLastStatus() { return lastStatus; }
    public Long getLastLatencyMs() { return lastLatencyMs; }
    public Integer getLastHttpStatus() { return lastHttpStatus; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
