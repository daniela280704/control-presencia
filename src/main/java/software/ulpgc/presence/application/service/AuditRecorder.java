package software.ulpgc.presence.application.service;

import software.ulpgc.presence.application.port.out.AuditLogRepository;
import software.ulpgc.presence.domain.model.AuditEntry;

import java.time.Instant;
import java.util.UUID;

final class AuditRecorder {
    private AuditRecorder() {
    }

    static void record(
            AuditLogRepository auditLogRepository,
            String actor,
            String action,
            String entityType,
            String entityId,
            String details
    ) {
        String effectiveActor = (actor == null || actor.isBlank()) ? "system" : actor.trim();
        auditLogRepository.append(new AuditEntry(
                "AUD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(),
                Instant.now(),
                effectiveActor,
                action,
                entityType,
                entityId,
                details
        ));
    }
}
