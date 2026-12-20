package com.apisentinel.api_sentinel.security;

import com.apisentinel.api_sentinel.entity.AuditEvent;
import com.apisentinel.api_sentinel.repository.AuditEventRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditService {

    private final AuditEventRepository auditEventRepository;

    public AuditService(AuditEventRepository auditEventRepository) {
        this.auditEventRepository = auditEventRepository;
    }

    @Transactional
    public void record(SentinelUserDetails actor, String action, String resourceType, Long resourceId, String metadata) {
        Long actorId = actor != null ? actor.getId() : null;
        String actorEmail = actor != null ? LogSanitizer.sanitize(actor.getEmail(), 254) : null;
        auditEventRepository.save(new AuditEvent(
                actorId,
                actorEmail,
                LogSanitizer.sanitize(action, 80),
                resourceType != null ? LogSanitizer.sanitize(resourceType, 48) : null,
                resourceId,
                metadata != null ? LogSanitizer.sanitize(metadata, 1000) : null
        ));
    }

    @Transactional
    public void recordAnonymous(String actorEmail, String action, String metadata) {
        auditEventRepository.save(new AuditEvent(
                null,
                actorEmail != null ? LogSanitizer.sanitize(actorEmail, 254) : null,
                LogSanitizer.sanitize(action, 80),
                "AUTH",
                null,
                metadata != null ? LogSanitizer.sanitize(metadata, 1000) : null
        ));
    }
}
