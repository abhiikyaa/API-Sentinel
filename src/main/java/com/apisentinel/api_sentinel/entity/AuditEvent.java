package com.apisentinel.api_sentinel.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "audit_events")
public class AuditEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "actor_id")
    private Long actorId;

    @Column(name = "actor_email", length = 254)
    private String actorEmail;

    @Column(nullable = false, length = 80)
    private String action;

    @Column(name = "resource_type", length = 48)
    private String resourceType;

    @Column(name = "resource_id")
    private Long resourceId;

    @Column(name = "safe_metadata", length = 1000)
    private String safeMetadata;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    protected AuditEvent() {
    }

    public AuditEvent(Long actorId, String actorEmail, String action,
                      String resourceType, Long resourceId, String safeMetadata) {
        this.actorId = actorId;
        this.actorEmail = actorEmail;
        this.action = action;
        this.resourceType = resourceType;
        this.resourceId = resourceId;
        this.safeMetadata = safeMetadata;
        this.occurredAt = Instant.now();
    }

    public Long getId() { return id; }
    public Long getActorId() { return actorId; }
    public String getActorEmail() { return actorEmail; }
    public String getAction() { return action; }
    public String getResourceType() { return resourceType; }
    public Long getResourceId() { return resourceId; }
    public String getSafeMetadata() { return safeMetadata; }
    public Instant getOccurredAt() { return occurredAt; }
}
