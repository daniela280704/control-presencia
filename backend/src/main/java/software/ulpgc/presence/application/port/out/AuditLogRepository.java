package software.ulpgc.presence.application.port.out;

import software.ulpgc.presence.domain.model.AuditEntry;

import java.util.List;

public interface AuditLogRepository {
    AuditEntry append(AuditEntry entry);

    List<AuditEntry> findRecent(int limit);
}
