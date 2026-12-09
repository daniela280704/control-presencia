package software.ulpgc.presence.application.port.in;

import software.ulpgc.presence.domain.model.AuditEntry;

import java.util.List;

public interface QueryAuditLogUseCase {
    List<AuditEntry> getRecentEntries(int limit);
}
