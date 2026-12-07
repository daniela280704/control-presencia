package software.ulpgc.presence.domain.model;

import java.time.Instant;

public record AuditEntry(
        String id,
        Instant timestamp,
        String actor,
        String action,
        String entityType,
        String entityId,
        String details
) {
}
