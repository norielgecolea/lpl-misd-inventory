package org.lpu.nors.codes.asset.lifecycle.dto;

import java.time.Instant;
import java.util.UUID;
import org.lpu.nors.codes.asset.lifecycle.model.LifecycleEvent;

public final class LifecycleDtos {

    private LifecycleDtos() {
    }

    public record LifecycleEventResponse(
            UUID id,
            String eventType,
            Instant occurredAt,
            String actorUsername,
            String fromStatus,
            String toStatus,
            String details
    ) {
        public static LifecycleEventResponse from(LifecycleEvent event) {
            return new LifecycleEventResponse(
                    event.getId(),
                    event.getEventType(),
                    event.getOccurredAt(),
                    event.getActor() == null ? null : event.getActor().getUsername(),
                    event.getFromStatus(),
                    event.getToStatus(),
                    event.getDetails()
            );
        }
    }
}
