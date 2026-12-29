package org.lpu.nors.codes.asset.audit.service;

import java.util.UUID;
import org.lpu.nors.codes.asset.audit.model.AuditLog;
import org.lpu.nors.codes.asset.audit.repository.AuditLogRepository;
import org.lpu.nors.codes.asset.security.AuthenticatedUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Service
public class AuditService {

    private final AuditLogRepository auditLogRepository;

    public AuditService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional
    public void record(AuthenticatedUser actor, String action, String entityType, UUID entityId, String details) {
        if (actor == null) {
            record(null, "unknown", action, entityType, entityId, details);
            return;
        }
        record(actor.getId(), actor.getUsername(), action, entityType, entityId, details);
    }

    @Transactional
    public void record(
            UUID actorId,
            String actorUsername,
            String action,
            String entityType,
            UUID entityId,
            String details
    ) {
        AuditLog log = new AuditLog();
        log.setActorId(actorId);
        log.setActorUsername(actorUsername == null || actorUsername.isBlank() ? "unknown" : actorUsername);
        log.setAction(action);
        log.setEntityType(entityType);
        log.setEntityId(entityId);
        log.setDetails(details);
        log.setClientIp(clientIp());
        auditLogRepository.save(log);
    }

    private static String clientIp() {
        var attributes = RequestContextHolder.getRequestAttributes();
        if (!(attributes instanceof ServletRequestAttributes servlet)) {
            return null;
        }
        var request = servlet.getRequest();
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
