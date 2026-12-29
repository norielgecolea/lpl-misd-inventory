package org.lpu.nors.codes.asset.audit.dto;

import java.time.Instant;
import java.util.UUID;
import org.lpu.nors.codes.asset.audit.model.AuditLog;

public record AuditLogResponse(
        UUID id,
        Instant occurredAt,
        UUID actorId,
        String actorUsername,
        String action,
        String entityType,
        UUID entityId,
        String details,
        String clientIp
) {
    public static AuditLogResponse from(AuditLog log) {
        return new AuditLogResponse(
                log.getId(),
                log.getOccurredAt(),
                log.getActorId(),
                log.getActorUsername(),
                log.getAction(),
                log.getEntityType(),
                log.getEntityId(),
                log.getDetails(),
                log.getClientIp()
        );
    }
}
